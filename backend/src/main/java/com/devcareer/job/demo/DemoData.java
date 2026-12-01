package com.devcareer.job.demo;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.source.NormalizedJobPosting;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 가상 공고 생성기. 난수를 쓰지 않아 언제 만들어도 같은 구성이 나온다(날짜만 현재 기준).
 * 회사명에는 모두 "(가상)" 을 붙이고, 링크는 공고가 아닌 소스 첫 화면을 가리킨다.
 */
final class DemoData {

	static final String ID_PREFIX = "DEMO-";
	private static final int SPREAD = 156;
	/** 자주 찾는 조합(서울·판교 + 백엔드/프론트 대표 스택)이 비지 않도록 더 만드는 공고 수 */
	private static final int POPULAR = 24;
	static final int SIZE = SPREAD + POPULAR;
	private static final List<String> HUBS = List.of("서울 강남구", "서울 마포구", "서울 영등포구", "경기 성남시 분당구");

	private static final JobSource S = JobSource.SARAMIN;
	private static final JobSource W = JobSource.WORK24;
	private static final JobSource A = JobSource.ALIO;

	/** 소스별 원천 직무 코드를 써서 실제 수집과 같은 매핑 경로를 탄다. null 은 그 소스에 해당 직무가 없음 */
	private record Role(String saraminCode, String work24Code, List<String> titles, List<String> stacks) {
	}

	private static final List<Role> ROLES = List.of(
			role("84", null, "백엔드 개발자|서버 개발자",
					"Java|Spring Boot|JPA|Spring|MyBatis|Kotlin|MySQL|MariaDB|Redis|Kafka"),
			role("84", null, "파이썬 백엔드 개발자|웹 백엔드 개발자",
					"Python|Django|FastAPI|Flask|Ruby|Ruby on Rails|PHP|Laravel|PostgreSQL|AWS"),
			role("84", null, "API 플랫폼 개발자|서버 플랫폼 엔지니어",
					"Node.js|NestJS|Express|Go|MongoDB|RabbitMQ|Elasticsearch|GraphQL|Redis|Docker"),
			role("92", null, "프론트엔드 개발자|웹 UI 개발자",
					"React|TypeScript|JavaScript|Vue.js|Next.js|Nuxt.js|Angular|Svelte|HTML|CSS|jQuery|Git"),
			role("2232", null, "풀스택 개발자", "React|Node.js|TypeScript|Spring Boot|Vue.js|PostgreSQL|Docker"),
			role("86", "133207", "모바일 앱 개발자|앱 서비스 개발자",
					"Android|Kotlin|iOS|Swift|Objective-C|Flutter|React Native|Java|Git"),
			role("83", "135200", "데이터 엔지니어|머신러닝 엔지니어|데이터 분석가",
					"Python|Spark|Hadoop|Kafka|PyTorch|TensorFlow|PostgreSQL|AWS|GCP|Elasticsearch"),
			role("146", "134100", "DevOps 엔지니어|클라우드 인프라 엔지니어",
					"AWS|Docker|Kubernetes|Terraform|Jenkins|Linux|Nginx|Azure|GCP|Git"),
			role("80", "133206", "게임 클라이언트 프로그래머|게임 서버 프로그래머", "Unity|C#|Unreal|C++|.NET|Redis|MySQL"),
			role("128", "133102", "임베디드 소프트웨어 개발자|펌웨어 개발자", "C|C++|Linux|Rust|Python"),
			role("90", "134200", "정보보안 담당자|보안 엔지니어", "Linux|Python|AWS|Nginx|C"),
			role("99", null, "QA 엔지니어|테스트 자동화 엔지니어", "Python|Java|Jenkins|JavaScript|Git"),
			role("87", "133301", "웹 개발자|웹 서비스 유지보수 개발자", "JSP|jQuery|Java|Spring|Oracle|PHP|HTML|CSS|MSSQL"),
			role("101", "133200", "응용 소프트웨어 개발자|업무 시스템 개발자", "C#|.NET|MSSQL|Java|Oracle|MyBatis"),
			role(null, null, "전산직(정보시스템 운영)|정보화 담당 직원|IT 직렬 채용", "Java|Oracle|Linux|PostgreSQL|JSP"));

	/** 시도 16곳 전부와 주요 시군구 */
	private static final List<String> REGIONS = List.of("서울 강남구", "서울 마포구", "서울 영등포구", "서울 서초구", "서울 구로구",
			"서울", "경기 성남시 분당구", "경기 수원시 영통구", "경기 안양시 동안구", "경기", "서울 송파구", "서울 성동구",
			"부산 해운대구", "부산", "대구 수성구", "인천 연수구", "대전 유성구", "대전", "울산 남구", "세종",
			"강원 원주시", "충북 청주시", "충남 천안시", "전북 전주시", "광주 광산구", "전남 여수시", "경북 구미시",
			"경남 창원시", "제주 제주시");

	/** 실존 상호와 겹치지 않도록 지어낸 이름 대신 번호를 붙인 자리표시 이름을 쓴다. */
	private static final int COMPANY_COUNT = 24;
	private static final int INSTITUTION_COUNT = 4;

	private DemoData() {
	}

	static List<NormalizedJobPosting> postings(Instant now) {
		List<NormalizedJobPosting> result = new ArrayList<>(SIZE);
		for (int i = 0; i < SIZE; i++) {
			boolean popular = i >= SPREAD;
			int k = i - SPREAD;
			// 인기 조합은 Java 백엔드(0번)와 프론트엔드(3번)를 번갈아 만든다
			int roleIndex = popular ? (k % 2) * 3 : i % ROLES.size();
			int round = popular ? k / 2 : i / ROLES.size();
			Role role = ROLES.get(roleIndex);
			JobSource source = source(role, roleIndex + round);
			List<String> stacks = popular ? popularStacks(role.stacks(), round) : stacks(role.stacks(), round);
			String title = role.titles().get(round % role.titles().size());
			if (i % 3 == 0) {
				title += " (" + String.join(", ", stacks.subList(0, Math.min(2, stacks.size()))) + ")";
			}
			CareerType career = switch ((i + round) % 5) {
				case 0, 1 -> CareerType.EXPERIENCED;
				case 2 -> CareerType.NEW;
				case 3 -> CareerType.ANY;
				default -> i % 2 == 0 ? CareerType.EXPERIENCED : CareerType.NEW;
			};
			if (popular) {
				career = List.of(CareerType.NEW, CareerType.EXPERIENCED, CareerType.ANY).get(round % 3);
			}
			Integer min = career == CareerType.EXPERIENCED ? 1 + i % 7 : null;
			Integer max = career == CareerType.EXPERIENCED && i % 4 != 0 ? min + 2 + i % 4 : null;
			// 드물게 지역 미상
			String region = popular ? HUBS.get((k / 6) % HUBS.size())
					: i % 53 == 52 ? null : REGIONS.get((i * 7) % REGIONS.size());
			String company = source == A ? "(가상) 예시공공기관 %02d".formatted(1 + i % INSTITUTION_COUNT)
					: "(가상) 예시회사 %02d".formatted(1 + (i * 5) % COMPANY_COUNT);
			boolean closed = i % 19 == 18;
			// 6건 중 1건은 상시 채용. 나머지는 최소 3일 뒤 마감(하루 한 번 다시 적재한다)
			Instant closesAt = closed ? now.minus(1 + i % 5, ChronoUnit.DAYS)
					: i % 6 == 5 ? null : now.plus(3 + (i * 11) % 45, ChronoUnit.DAYS);
			// 사람인은 실제로도 본문이 없다
			String description = source == S ? null
					: "[데모 데이터] 실제 채용 공고가 아닙니다.\n\n담당 업무\n- " + role.titles().get(round % role.titles().size())
							+ " 업무\n\n사용 기술\n- " + String.join(", ", stacks);
			String url = switch (source) {
				case SARAMIN -> "https://www.saramin.co.kr";
				case WORK24 -> "https://www.work24.go.kr";
				case ALIO -> i % 2 == 0 ? "https://job.alio.go.kr" : null;
			};
			result.add(new NormalizedJobPosting(source, ID_PREFIX + "%03d".formatted(i + 1), title, company,
					List.of(categoryCode(role, source)), null, region, career, min, max,
					i % 8 == 7 ? "계약직" : "정규직", i % 3 == 0 ? "학력무관" : i % 3 == 1 ? "대졸(4년) 이상" : null,
					source == A ? null : i % 2 == 0 ? "면접 후 결정" : (3200 + i % 9 * 300) + "만원 이상", description,
					keywords(stacks), now.minus(i * 5L + 1, ChronoUnit.HOURS), closesAt, url, !closed));
		}
		return result;
	}

	private static JobSource source(Role role, int turn) {
		if (role.saraminCode() == null) {
			return A;
		}
		return role.work24Code() != null && turn % 2 == 0 ? W : S;
	}

	private static String categoryCode(Role role, JobSource source) {
		return switch (source) {
			case SARAMIN -> role.saraminCode();
			case WORK24 -> role.work24Code();
			case ALIO -> "R600020";
		};
	}

	/** 직무의 기술 목록을 돌아가며 3~4개씩 골라, 목록의 모든 기술이 여러 공고에 나오게 한다. */
	private static List<String> stacks(List<String> pool, int round) {
		int count = 3 + round % 2;
		Set<String> picked = new LinkedHashSet<>();
		for (int k = 0; k < count; k++) {
			picked.add(pool.get((round * 3 + k) % pool.size()));
		}
		return List.copyOf(picked);
	}

	/** 목록 앞의 대표 기술 두 개는 항상 넣고 하나를 더한다. */
	private static List<String> popularStacks(List<String> pool, int round) {
		return List.of(pool.get(0), pool.get(1), pool.get(2 + round % (pool.size() - 2)));
	}

	/** 사전이 일반 단어로 오인하지 않도록 별칭으로만 찾는 기술은 별칭으로 적는다. */
	private static String keywords(List<String> stacks) {
		return String.join(",", stacks.stream().map(name -> switch (name) {
			case "C" -> "C언어";
			case "Go" -> "Golang";
			case "Express" -> "Express.js";
			default -> name;
		}).toList());
	}

	private static Role role(String saraminCode, String work24Code, String titles, String stacks) {
		return new Role(saraminCode, work24Code, List.of(titles.split("\\|")), List.of(stacks.split("\\|")));
	}
}
