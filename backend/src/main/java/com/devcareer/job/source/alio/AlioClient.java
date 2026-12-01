package com.devcareer.job.source.alio;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.source.JobSourceClient;
import com.devcareer.job.source.JobSourceException;
import com.devcareer.job.source.NormalizedJobPosting;
import com.devcareer.job.source.SourceHttp;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 재정경제부 공공기관 채용정보 조회서비스 (docs/sources/alio.md).
 * 진행 중인 정보통신(NCS) 공고를 매번 전부 받는다. 목록에 지원 자격·우대 내용이 있어 상세 호출은 하지 않는다.
 */
@Component
public class AlioClient implements JobSourceClient {

	private static final Logger log = LoggerFactory.getLogger(AlioClient.class);
	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	/** NCS 대분류: 정보통신 */
	private static final String IT_NCS_CODE = "R600020";

	private final AlioProperties properties;
	private final RestClient http;
	private final JsonMapper json = JsonMapper.builder().build();

	public AlioClient(AlioProperties properties, RestClient.Builder builder) {
		this.properties = properties;
		this.http = SourceHttp.client(builder);
	}

	@Override
	public JobSource source() {
		return JobSource.ALIO;
	}

	@Override
	public boolean isEnabled() {
		return properties.apiKey() != null && !properties.apiKey().isBlank();
	}

	@Override
	public Instant fetch(FetchRequest request, Consumer<List<NormalizedJobPosting>> sink) {
		Set<String> seen = new HashSet<>();
		for (int page = 1; page <= properties.maxPages(); page++) {
			JsonNode root = call(page);
			List<NormalizedJobPosting> batch = new ArrayList<>();
			int received = 0;
			for (JsonNode element : root.path("result")) {
				received++;
				// 명세(swagger)는 항목을 item 으로 한 번 감싼 형태로 적혀 있어 둘 다 받는다
				NormalizedJobPosting posting = normalize(element.has("item") ? element.get("item") : element);
				if (posting != null && seen.add(posting.sourceId())) {
					batch.add(posting);
				}
			}
			if (batch.isEmpty()) {
				break;
			}
			sink.accept(batch);
			if (received < properties.pageSize()
					|| (long) page * properties.pageSize() >= root.path("totalCount").asLong(Long.MAX_VALUE)) {
				break;
			}
		}
		return null;
	}

	private JsonNode call(int page) {
		URI target = UriComponentsBuilder.fromUriString(properties.baseUrl())
				.path("/list")
				.queryParam("serviceKey", "{key}")
				.queryParam("resultType", "json")
				.queryParam("ncsCdLst", IT_NCS_CODE)
				.queryParam("ongoingYn", "Y")
				.queryParam("numOfRows", properties.pageSize())
				.queryParam("pageNo", page)
				.encode()
				.build(decodedKey());
		String body = SourceHttp.get(http, target, "application/json", "공공기관 채용정보");
		JsonNode root;
		try {
			root = json.readTree(body);
		}
		catch (JacksonException e) {
			throw new JobSourceException("공공기관 채용정보 응답이 JSON 이 아닙니다 (인증키·활용신청 상태 확인)");
		}
		if (!root.path("result").isArray()) {
			String reason = root.path("resultMsg").asString(
					root.path("OpenAPI_ServiceResponse").path("cmmMsgHeader").path("errMsg").asString("알 수 없는 응답"));
			throw new JobSourceException("공공기관 채용정보 오류: " + reason);
		}
		return root;
	}

	/** 공공데이터포털은 Encoding 키와 Decoding 키를 함께 주므로 어느 쪽을 넣어도 되게 한다. */
	private String decodedKey() {
		String key = properties.apiKey().strip();
		return key.contains("%") ? URLDecoder.decode(key, StandardCharsets.UTF_8) : key;
	}

	private NormalizedJobPosting normalize(JsonNode item) {
		String id = text(item, "recrutPblntSn");
		String title = text(item, "recrutPbancTtl");
		String company = text(item, "instNm");
		Instant posted = date(text(item, "pbancBgngYmd"), LocalTime.MIN);
		if (id == null || title == null || company == null || posted == null) {
			log.warn("공공기관 공고 건너뜀: 필수 항목 누락 sn={}", id);
			return null;
		}
		CareerType careerType = switch (item.path("recrutSe").asString("")) {
			case "R2010" -> CareerType.NEW;
			case "R2020" -> CareerType.EXPERIENCED;
			default -> CareerType.ANY;
		};
		String url = text(item, "srcUrl");
		if (url != null && !url.startsWith("http://") && !url.startsWith("https://")) {
			url = null;
		}
		List<String> categories = Arrays.stream(item.path("ncsCdLst").asString("").split(","))
				.map(String::strip)
				.filter(s -> !s.isEmpty())
				.toList();
		return new NormalizedJobPosting(JobSource.ALIO, id, title, company, categories, null,
				text(item, "workRgnNmLst"), careerType, null, null, text(item, "hireTypeNmLst"),
				text(item, "acbgCondNmLst"), null, description(item), null, posted,
				date(text(item, "pbancEndYmd"), LocalTime.of(23, 59, 59)), url,
				!"N".equals(item.path("ongoingYn").asString("Y")));
	}

	private static String description(JsonNode item) {
		StringBuilder result = new StringBuilder();
		append(result, "지원 자격", text(item, "aplyQlfcCn"));
		append(result, "우대 내용", text(item, "prefCn"));
		append(result, "우대 조건", text(item, "prefCondCn"));
		append(result, "전형 방법", text(item, "scrnprcdrMthdExpln"));
		return result.isEmpty() ? null : result.toString();
	}

	private static void append(StringBuilder target, String heading, String body) {
		if (body != null) {
			if (!target.isEmpty()) {
				target.append("\n\n");
			}
			target.append('[').append(heading).append("]\n").append(body);
		}
	}

	private static String text(JsonNode item, String field) {
		String value = HtmlUtils.htmlUnescape(item.path(field).asString("")).strip();
		return value.isEmpty() ? null : value;
	}

	private static Instant date(String value, LocalTime time) {
		if (value == null) {
			return null;
		}
		try {
			return LocalDate.parse(value.replace("-", ""), DateTimeFormatter.BASIC_ISO_DATE)
					.atTime(time).atZone(SEOUL).toInstant();
		}
		catch (DateTimeParseException e) {
			return null;
		}
	}
}
