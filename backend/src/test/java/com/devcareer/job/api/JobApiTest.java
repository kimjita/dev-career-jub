package com.devcareer.job.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devcareer.job.TestcontainersConfiguration;
import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobPostingRepository;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.source.NormalizedJobPosting;
import com.devcareer.job.sync.JobUpsertService;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = { "app.sync.enabled=false", "spring.jpa.properties.hibernate.generate_statistics=true" })
@AutoConfigureMockMvc
class JobApiTest {

	private static final Instant BASE = Instant.parse("2026-11-01T00:00:00Z");

	@Autowired
	MockMvc mvc;
	@Autowired
	JobUpsertService upsertService;
	@Autowired
	JobPostingRepository postings;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	EntityManagerFactory entityManagerFactory;

	/** A(최신) → E(가장 오래됨). E 는 마감. */
	@BeforeEach
	void data() {
		jdbc.execute("truncate job_posting cascade");
		upsertService.upsert(List.of(
				posting("A", "Java Spring Boot 백엔드", "알파소프트", "84", "서울 > 강남구", CareerType.EXPERIENCED, 30, true),
				posting("B", "React 프론트엔드", "베타랩", "92", "서울", CareerType.NEW, null, true),
				posting("C", "Kotlin Spring Boot 서버", "감마_Cloud", "84", "경기 > 성남시 분당구", CareerType.ANY, 10, true),
				posting("D", "Java 데이터 100% 원격", "델타", null, null, CareerType.EXPERIENCED, 20, true),
				posting("E", "Java 마감 공고", "알파소프트", "84", "서울 > 강남구", CareerType.ANY, 5, false)));
	}

	private static NormalizedJobPosting posting(String id, String title, String company, String category, String region,
			CareerType career, Integer closesInDays, boolean active) {
		return new NormalizedJobPosting(JobSource.SARAMIN, id, title, company,
				category == null ? List.of() : List.of(category), null, region, career, null, null, "정규직", null, null,
				null, null, BASE.minus(id.charAt(0) - 'A', ChronoUnit.DAYS),
				closesInDays == null ? null : Instant.now().plus(closesInDays, ChronoUnit.DAYS),
				"https://example.invalid/" + id, active);
	}

	private ResultActions list(String... params) throws Exception {
		var request = get("/api/v1/jobs");
		for (int i = 0; i < params.length; i += 2) {
			request.param(params[i], params[i + 1]);
		}
		return mvc.perform(request).andExpect(status().isOk());
	}

	private void expectTitlesStartWith(ResultActions result, String... prefixes) throws Exception {
		String body = result.andReturn().getResponse().getContentAsString();
		List<String> urls = com.jayway.jsonpath.JsonPath.<List<Integer>>read(body, "$.content[*].id").stream()
				.map(id -> postings.findById(id.longValue()).orElseThrow().getSourceId())
				.toList();
		assertThat(urls).containsExactly(prefixes);
	}

	@Test
	void defaultListShowsOpenPostingsNewestFirst() throws Exception {
		ResultActions result = list()
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalElements").value(4))
				.andExpect(jsonPath("$.totalPages").value(1))
				.andExpect(jsonPath("$.content[0].source").value("SARAMIN"))
				.andExpect(jsonPath("$.content[0].companyName").value("알파소프트"))
				.andExpect(jsonPath("$.content[0].jobCategory.code").value("BACKEND"))
				.andExpect(jsonPath("$.content[0].region.code").value("11680"))
				.andExpect(jsonPath("$.content[0].region.name").value("서울 강남구"))
				.andExpect(jsonPath("$.content[0].careerType").value("EXPERIENCED"))
				.andExpect(jsonPath("$.content[0].careerMinYears").value(nullValue()))
				.andExpect(jsonPath("$.content[0].techStacks", contains("Java", "Spring Boot")))
				.andExpect(jsonPath("$.content[0].postedAt").value("2026-11-01T09:00:00+09:00"))
				.andExpect(jsonPath("$.content[0].description").doesNotExist())
				.andExpect(jsonPath("$.content[1].closesAt").value(nullValue()))
				.andExpect(jsonPath("$.content[1].region.name").value("서울"))
				.andExpect(jsonPath("$.content[3].jobCategory").value(nullValue()))
				.andExpect(jsonPath("$.content[3].region").value(nullValue()));
		expectTitlesStartWith(result, "A", "B", "C", "D");
	}

	@Test
	void keywordMatchesTitleOrCompanyIgnoringCaseAndTreatsWildcardsLiterally() throws Exception {
		expectTitlesStartWith(list("keyword", "spring boot"), "A", "C");
		expectTitlesStartWith(list("keyword", "알파"), "A");
		expectTitlesStartWith(list("keyword", "  베타랩 "), "B");
		expectTitlesStartWith(list("keyword", "%"), "D");
		expectTitlesStartWith(list("keyword", "_"), "C");
		expectTitlesStartWith(list("keyword", "\\"));
		expectTitlesStartWith(list("keyword", "   "), "A", "B", "C", "D");
	}

	@Test
	void filtersByCategoryCareerAndRegion() throws Exception {
		expectTitlesStartWith(list("jobCategory", "BACKEND"), "A", "C");
		expectTitlesStartWith(list("careerType", "NEW"), "B", "C");
		expectTitlesStartWith(list("careerType", "EXPERIENCED"), "A", "C", "D");
		expectTitlesStartWith(list("careerType", "ANY"), "C");
		expectTitlesStartWith(list("region", "11000"), "A", "B");
		expectTitlesStartWith(list("region", "11680"), "A");
		expectTitlesStartWith(list("region", "41000"), "C");
		expectTitlesStartWith(list("region", "99999"));
		expectTitlesStartWith(list("jobCategory", "NOPE"));
	}

	@Test
	void techStacksRequireAll() throws Exception {
		expectTitlesStartWith(list("techStacks", "Java"), "A", "D");
		expectTitlesStartWith(list("techStacks", "Java,Spring Boot"), "A");
		expectTitlesStartWith(list("techStacks", "spring boot", "techStacks", "KOTLIN"), "C");
		expectTitlesStartWith(list("techStacks", "Java,React"));
		expectTitlesStartWith(list("techStacks", "없는기술"));
		expectTitlesStartWith(list("techStacks", ""), "A", "B", "C", "D");
	}

	@Test
	void combinesAllFilters() throws Exception {
		expectTitlesStartWith(list("keyword", "백엔드", "jobCategory", "BACKEND", "careerType", "EXPERIENCED",
				"region", "11000", "techStacks", "Java,Spring Boot", "sort", "closesAt,asc"), "A");
		expectTitlesStartWith(list("jobCategory", "BACKEND", "careerType", "NEW", "region", "41000", "techStacks",
				"Kotlin"), "C");
		list("jobCategory", "FRONTEND", "region", "41000").andExpect(jsonPath("$.totalElements").value(0))
				.andExpect(jsonPath("$.totalPages").value(0))
				.andExpect(jsonPath("$.content", empty()));
	}

	@Test
	void sortsByDeadlineWithOpenEndedLast() throws Exception {
		expectTitlesStartWith(list("sort", "closesAt,asc"), "C", "D", "A", "B");
	}

	@Test
	void paginatesAtBoundaries() throws Exception {
		expectTitlesStartWith(list("size", "3").andExpect(jsonPath("$.totalPages").value(2)), "A", "B", "C");
		expectTitlesStartWith(list("size", "3", "page", "1"), "D");
		expectTitlesStartWith(list("size", "3", "page", "2").andExpect(jsonPath("$.totalElements").value(4)));
		list("size", "1").andExpect(jsonPath("$.totalPages").value(4));
		list("size", "4").andExpect(jsonPath("$.totalPages").value(1));
		list("size", "100").andExpect(jsonPath("$.content", hasSize(4)));
		list("page", "100000").andExpect(jsonPath("$.content", empty()));
	}

	@ParameterizedTest
	@ValueSource(strings = { "page=-1", "page=abc", "page=100001", "page=99999999999", "size=0", "size=101",
			"size=-5", "size=x", "careerType=SENIOR", "careerType=new", "sort=title,asc", "sort=postedAt",
			"sort=postedAt,asc" })
	void rejectsBadParameters(String parameter) throws Exception {
		String[] pair = parameter.split("=", 2);
		mvc.perform(get("/api/v1/jobs").param(pair[0], pair[1]))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.detail").isNotEmpty());
	}

	@Test
	void rejectsOversizedOrUnsafeInput() throws Exception {
		mvc.perform(get("/api/v1/jobs").param("keyword", "a".repeat(101))).andExpect(status().isBadRequest());
		mvc.perform(get("/api/v1/jobs").param("keyword", "a\0b")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/v1/jobs").param("region", "\0")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/v1/jobs").param("techStacks",
				String.join(",", java.util.stream.IntStream.range(0, 21).mapToObj(i -> "t" + i).toList())))
				.andExpect(status().isBadRequest());
	}

	@Test
	void showsDetailIncludingClosedPosting() throws Exception {
		long id = postings.findBySourceAndSourceId(JobSource.SARAMIN, "E").orElseThrow().getId();

		mvc.perform(get("/api/v1/jobs/{id}", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CLOSED"))
				.andExpect(jsonPath("$.employmentType").value("정규직"))
				.andExpect(jsonPath("$.education").value(nullValue()))
				.andExpect(jsonPath("$.salaryText").value(nullValue()))
				.andExpect(jsonPath("$.description").value(nullValue()))
				.andExpect(jsonPath("$.sourceUrl").value("https://example.invalid/E"))
				.andExpect(jsonPath("$.region.name").value("서울 강남구"))
				.andExpect(jsonPath("$.techStacks", containsInAnyOrder("Java")));
	}

	@Test
	void returnsProblemDetailForMissingOrMalformedId() throws Exception {
		mvc.perform(get("/api/v1/jobs/999999999"))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("공고를 찾을 수 없습니다."));
		mvc.perform(get("/api/v1/jobs/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		mvc.perform(get("/api/v1/nothing"))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void listsFilterOptions() throws Exception {
		mvc.perform(get("/api/v1/filters"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.jobCategories[0].code").value("GAME"))
				.andExpect(jsonPath("$.jobCategories", hasSize(13)))
				.andExpect(jsonPath("$.jobCategories[12].code").value("IT"))
				.andExpect(jsonPath("$.regions", hasSize(16)))
				.andExpect(jsonPath("$.regions[0].code").value("11000"))
				.andExpect(jsonPath("$.regions[0].children", hasSize(25)))
				.andExpect(jsonPath("$.regions[?(@.code=='36110')].children[*]", empty()))
				.andExpect(jsonPath("$.careerTypes", contains("NEW", "EXPERIENCED", "ANY")))
				.andExpect(jsonPath("$.techStacks[0]").value("Java"))
				.andExpect(jsonPath("$.demo").value(false));
	}

	@Test
	void listAndDetailDoNotGrowQueriesWithRows() throws Exception {
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

		statistics.clear();
		list("size", "3");
		assertThat(statistics.getPrepareStatementCount()).as("목록 + 건수 + 기술 스택").isEqualTo(3);

		statistics.clear();
		list();
		assertThat(statistics.getPrepareStatementCount()).as("건수는 한 페이지에 다 담기면 생략").isLessThanOrEqualTo(3);

		long id = postings.findBySourceAndSourceId(JobSource.SARAMIN, "A").orElseThrow().getId();
		statistics.clear();
		mvc.perform(get("/api/v1/jobs/{id}", id)).andExpect(status().isOk());
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
	}

	@Test
	void documentsApi() throws Exception {
		mvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/v1/jobs'].get").exists())
				.andExpect(jsonPath("$.paths['/api/v1/jobs/{id}'].get").exists())
				.andExpect(jsonPath("$.paths['/api/v1/filters'].get").exists())
				.andExpect(jsonPath("$.paths['/api/v1/admin/sync'].post").exists());
		mvc.perform(get("/swagger-ui")).andExpect(status().is3xxRedirection());
	}
}
