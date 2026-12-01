package com.devcareer.job.source.saramin;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.source.JobSourceClient;
import com.devcareer.job.source.JobSourceException;
import com.devcareer.job.source.NormalizedJobPosting;
import com.devcareer.job.source.SourceHttp;
import java.net.URI;
import java.time.Instant;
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

/** 사람인 채용공고 API (docs/sources/saramin.md). 상세 본문은 제공하지 않는다. */
@Component
public class SaraminClient implements JobSourceClient {

	private static final Logger log = LoggerFactory.getLogger(SaraminClient.class);

	/** 상위 직무 코드: IT개발·데이터 */
	private static final String IT_JOB_MID_CODE = "2";

	private final SaraminProperties properties;
	private final RestClient http;
	private final JsonMapper json = JsonMapper.builder().build();

	public SaraminClient(SaraminProperties properties, RestClient.Builder builder) {
		this.properties = properties;
		this.http = SourceHttp.client(builder);
	}

	@Override
	public JobSource source() {
		return JobSource.SARAMIN;
	}

	@Override
	public boolean isEnabled() {
		return properties.apiKey() != null && !properties.apiKey().isBlank();
	}

	/**
	 * 첫 수집은 최근 수정순으로 최대 페이지까지만 받는다. 이후에는 지난 기준 시각부터 오래된 수정순으로 받아,
	 * 페이지 상한에 걸려도 다음 실행이 이어서 받는다.
	 */
	@Override
	public Instant fetch(FetchRequest request, Consumer<List<NormalizedJobPosting>> sink) {
		Instant watermark = request.since();
		Set<String> seen = new HashSet<>();
		for (int page = 0; page < properties.maxPages(); page++) {
			JsonNode jobs = call(request.since(), page);
			List<NormalizedJobPosting> batch = new ArrayList<>();
			int received = 0;
			for (JsonNode job : jobs.path("job")) {
				received++;
				Instant modified = epoch(job, "modification-timestamp");
				if (modified != null && (watermark == null || modified.isAfter(watermark))) {
					watermark = modified;
				}
				NormalizedJobPosting posting = normalize(job);
				if (posting != null && seen.add(posting.sourceId())) {
					batch.add(posting);
				}
			}
			if (batch.isEmpty()) {
				break;
			}
			sink.accept(batch);
			if (received < properties.pageSize()
					|| (long) (page + 1) * properties.pageSize() >= jobs.path("total").asLong(Long.MAX_VALUE)) {
				break;
			}
		}
		return watermark;
	}

	private JsonNode call(Instant since, int page) {
		UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
				.path("/job-search")
				.queryParam("access-key", "{key}")
				.queryParam("job_mid_cd", IT_JOB_MID_CODE)
				.queryParam("start", page)
				.queryParam("count", properties.pageSize())
				.queryParam("sort", since == null ? "ud" : "ua");
		if (since != null) {
			uri.queryParam("updated_min", since.getEpochSecond());
		}
		URI target = uri.encode().build(properties.apiKey());
		String body = SourceHttp.get(http, target, "application/json", "사람인");
		JsonNode root;
		try {
			root = json.readTree(body);
		}
		catch (JacksonException e) {
			throw new JobSourceException("사람인 응답이 JSON 이 아닙니다");
		}
		// 오류는 HTTP 200 에 {code, message} 로 온다 (4 = 일일 호출 한도 초과)
		if (!root.has("jobs")) {
			throw new JobSourceException("사람인 오류 code=" + root.path("code").asString("?") + " "
					+ root.path("message").asString(""));
		}
		return root.get("jobs");
	}

	private NormalizedJobPosting normalize(JsonNode job) {
		String id = text(job.path("id"));
		JsonNode position = job.path("position");
		String title = text(position.path("title"));
		// 공식 문서의 JSON 예시는 company.detail.name, XML 예시는 company.name
		String company = text(job.path("company").path("detail").path("name"));
		if (company == null) {
			company = text(job.path("company").path("name"));
		}
		Instant posted = epoch(job, "posting-timestamp");
		if (id == null || title == null || company == null || posted == null) {
			log.warn("사람인 공고 건너뜀: 필수 항목 누락 id={}", id);
			return null;
		}
		JsonNode experience = position.path("experience-level");
		CareerType careerType = switch (experience.path("code").asString("0")) {
			case "1" -> CareerType.NEW;
			case "2" -> CareerType.EXPERIENCED;
			default -> CareerType.ANY;
		};
		// 마감 형식 1 = 접수 마감일. 채용시·상시·수시는 마감일이 의미 없다
		boolean fixedDeadline = "1".equals(job.path("close-type").path("code").asString("1"));
		return new NormalizedJobPosting(JobSource.SARAMIN, id, title, company,
				codes(position.path("job-code").path("code")), firstCode(position.path("location").path("code")),
				text(position.path("location").path("name")), careerType, years(experience.path("min")),
				years(experience.path("max")), text(position.path("job-type").path("name")),
				text(position.path("required-education-level").path("name")), text(job.path("salary").path("name")),
				null, text(job.path("keyword")), posted,
				fixedDeadline ? epoch(job, "expiration-timestamp") : null, text(job.path("url")),
				!"0".equals(job.path("active").asString("1")));
	}

	/** 문서 예시와 달리 &amp;gt; 같은 HTML 엔티티가 섞여 와도 풀어서 저장한다. */
	private static String text(JsonNode node) {
		String value = HtmlUtils.htmlUnescape(node.asString("")).strip();
		return value.isEmpty() ? null : value;
	}

	private static Instant epoch(JsonNode job, String field) {
		long seconds = job.path(field).asLong(0);
		return seconds > 0 ? Instant.ofEpochSecond(seconds) : null;
	}

	private static Integer years(JsonNode node) {
		int value = node.asInt(0);
		return value > 0 ? value : null;
	}

	private static List<String> codes(JsonNode node) {
		return Arrays.stream(node.asString("").split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
	}

	private static String firstCode(JsonNode node) {
		List<String> codes = codes(node);
		return codes.isEmpty() ? null : codes.getFirst();
	}
}
