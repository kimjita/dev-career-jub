package com.devcareer.job.source.work24;

import static com.devcareer.job.source.work24.Xml.child;
import static com.devcareer.job.source.work24.Xml.children;
import static com.devcareer.job.source.work24.Xml.text;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.source.JobSourceClient;
import com.devcareer.job.source.JobSourceException;
import com.devcareer.job.source.NormalizedJobPosting;
import com.devcareer.job.source.SourceHttp;
import java.net.URI;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.w3c.dom.Element;

/**
 * 고용24(워크넷) 채용정보 API (docs/sources/work24.md). 목록 + 상세(본문) 2단계.
 * 실제 응답으로 아직 검증하지 못했다: 날짜·경력 문자열 형식은 방어적으로 해석한다.
 */
@Component
public class Work24Client implements JobSourceClient {

	private static final Logger log = LoggerFactory.getLogger(Work24Client.class);
	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final Pattern DATE = Pattern.compile("(?<!\\d)(\\d{4}|\\d{2})[-./]?(\\d{2})[-./]?(\\d{2})(?!\\d)");
	private static final Pattern YEARS = Pattern.compile("(\\d{1,2})\\s*년");

	private static final int MAX_CONSECUTIVE_DETAIL_FAILURES = 3;

	private final Work24Properties properties;
	private final RestClient http;

	public Work24Client(Work24Properties properties, RestClient.Builder builder) {
		this.properties = properties;
		this.http = SourceHttp.client(builder);
	}

	@Override
	public JobSource source() {
		return JobSource.WORK24;
	}

	@Override
	public boolean isEnabled() {
		return properties.apiKey() != null && !properties.apiKey().isBlank();
	}

	@Override
	public Instant fetch(FetchRequest request, Consumer<List<NormalizedJobPosting>> sink) {
		Set<String> seen = new LinkedHashSet<>();
		int detailCalls = 0;
		int consecutiveFailures = 0;
		for (int page = 1; page <= properties.maxPages(); page++) {
			Element root = call("/cm/openApi/call/wk/callOpenApiSvcInfo210L01.do", "wantedRoot",
					UriComponentsBuilder.newInstance()
							.queryParam("callTp", "L")
							.queryParam("startPage", page)
							.queryParam("display", properties.pageSize())
							.queryParam("occupation", String.join("|", properties.occupationCodes()))
							.queryParam("sortOrderBy", "DESC"));
			List<Element> items = children(root, "wanted");
			List<NormalizedJobPosting> batch = new ArrayList<>();
			for (Element item : items) {
				String id = text(item, "wantedAuthNo");
				if (id == null || !seen.add(id)) {
					continue;
				}
				Element detail = null;
				if (!request.hasDetail().test(id)) {
					// 상세 호출 상한을 넘은 신규 공고는 본문 없이 저장하지 않고 다음 실행에서 받는다
					if (detailCalls >= properties.maxDetailCalls()) {
						continue;
					}
					detailCalls++;
					try {
						detail = call("/cm/openApi/call/wk/callOpenApiSvcInfo210D01.do", "wantedDtl",
								UriComponentsBuilder.newInstance()
										.queryParam("callTp", "D")
										.queryParam("wantedAuthNo", id)
										.queryParam("infoSvc", "VALIDATION"));
						consecutiveFailures = 0;
					}
					catch (JobSourceException e) {
						// 한 건의 실패는 건너뛰고(다음 실행에서 재시도), 연달아 실패하면 소스 장애로 본다
						if (++consecutiveFailures >= MAX_CONSECUTIVE_DETAIL_FAILURES) {
							if (!batch.isEmpty()) {
								sink.accept(batch);
							}
							throw e;
						}
						log.warn("고용24 상세 조회 실패 wantedAuthNo={}: {}", id, e.getMessage());
						continue;
					}
				}
				NormalizedJobPosting posting = normalize(item, detail);
				if (posting != null) {
					batch.add(posting);
				}
			}
			if (!batch.isEmpty()) {
				sink.accept(batch);
			}
			if (items.size() < properties.pageSize()) {
				break;
			}
		}
		return null;
	}

	private Element call(String path, String expectedRoot, UriComponentsBuilder query) {
		UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
				.path(path)
				.queryParam("authKey", "{key}")
				.queryParam("returnType", "XML")
				.queryParams(query.build().getQueryParams());
		URI target = uri.encode().build(properties.apiKey());
		Element root = Xml.parse(SourceHttp.get(http, target, "application/xml", "고용24"));
		if (!root.getTagName().equals(expectedRoot)) {
			// 예: <GO24><error>개인회원은 사용할 수 없는 OPEN-API입니다.</error></GO24>
			String error = text(root, "error");
			if (error == null) {
				error = text(root, "message");
			}
			throw new JobSourceException("고용24 오류: " + (error != null ? error : "예상 밖의 응답 " + root.getTagName()));
		}
		return root;
	}

	/** @param detail 이미 본문을 저장한 공고면 null */
	private NormalizedJobPosting normalize(Element item, Element detail) {
		String id = text(item, "wantedAuthNo");
		String title = text(item, "title");
		String company = text(item, "company");
		Instant posted = date(text(item, "regDt"), LocalTime.MIN);
		if (title == null || company == null || posted == null) {
			log.warn("고용24 공고 건너뜀: 필수 항목 누락 wantedAuthNo={}", id);
			return null;
		}
		Element info = child(detail, "wantedInfo");
		String careerText = text(item, "career");
		String enterCode = text(info, "enterTpCd");
		CareerType careerType = enterCode != null ? careerByCode(enterCode) : careerByText(careerText);
		Integer minYears = null;
		if (careerText != null) {
			Matcher matcher = YEARS.matcher(careerText);
			if (matcher.find()) {
				minYears = Integer.valueOf(matcher.group(1));
			}
		}
		String jobsCd = text(item, "jobsCd");
		String salary = joinPresent(text(item, "salTpNm"), text(item, "sal"));
		return new NormalizedJobPosting(JobSource.WORK24, id, title, company,
				jobsCd == null ? List.of() : List.of(jobsCd), text(info, "regionCd"), text(item, "region"), careerType,
				minYears, null, text(info, "empTpNm"), text(item, "minEdubg"), salary, text(info, "jobCont"),
				keywords(info), posted, date(text(item, "closeDt"), LocalTime.of(23, 59, 59)),
				text(item, "wantedInfoUrl"), true);
	}

	private static String joinPresent(String... parts) {
		String joined = Arrays.stream(parts).filter(Objects::nonNull)
				.collect(Collectors.joining(" "));
		return joined.isEmpty() ? null : joined;
	}

	private static String keywords(Element info) {
		String joined = children(info, "keywordList").stream()
				.flatMap(list -> children(list, "srchKeywordNm").stream())
				.map(e -> e.getTextContent().strip())
				.filter(s -> !s.isEmpty())
				.collect(Collectors.joining(","));
		return joined.isEmpty() ? null : joined;
	}

	private static CareerType careerByCode(String code) {
		return switch (code) {
			case "N" -> CareerType.NEW;
			case "E" -> CareerType.EXPERIENCED;
			default -> CareerType.ANY;
		};
	}

	private static CareerType careerByText(String value) {
		if (value == null) {
			return CareerType.ANY;
		}
		boolean newcomer = value.contains("신입");
		boolean experienced = value.contains("경력") && !value.contains("무관");
		if (newcomer == experienced) {
			return CareerType.ANY;
		}
		return newcomer ? CareerType.NEW : CareerType.EXPERIENCED;
	}

	/** 문자열에서 첫 날짜를 찾는다. 없으면(예: "채용시까지") null. */
	static Instant date(String value, LocalTime time) {
		if (value == null) {
			return null;
		}
		Matcher matcher = DATE.matcher(value);
		if (!matcher.find()) {
			return null;
		}
		int year = Integer.parseInt(matcher.group(1));
		try {
			return LocalDate.of(year < 100 ? 2000 + year : year, Integer.parseInt(matcher.group(2)),
					Integer.parseInt(matcher.group(3))).atTime(time).atZone(SEOUL).toInstant();
		}
		catch (DateTimeException e) {
			return null;
		}
	}
}
