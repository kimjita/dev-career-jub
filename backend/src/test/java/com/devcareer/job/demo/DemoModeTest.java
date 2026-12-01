package com.devcareer.job.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devcareer.job.TestcontainersConfiguration;
import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobPostingRepository;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.source.NormalizedJobPosting;
import com.devcareer.job.sync.JobUpsertService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.admin.token=test-admin-token")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DemoModeTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	DemoSeeder seeder;
	@Autowired
	JobPostingRepository postings;
	@Autowired
	JobUpsertService upsertService;

	private int count(String sql) {
		return jdbc.queryForObject(sql, Integer.class);
	}

	@Test
	void seedsOnStartupAndIdempotently() {
		seeder.run(new DefaultApplicationArguments());

		assertThat(count("select count(*) from job_posting")).isEqualTo(DemoData.SIZE).isBetween(100, 200);
		assertThat(count("select count(*) from job_posting where not demo")).isZero();
		assertThat(count("select count(*) from job_posting where company_name not like '(가상)%'")).isZero();
		assertThat(jdbc.queryForList("select distinct source_url from job_posting where source_url is not null",
				String.class)).containsExactlyInAnyOrder("https://www.saramin.co.kr", "https://www.work24.go.kr",
						"https://job.alio.go.kr");
	}

	@Test
	void everyFilterValueHasOpenPostings() {
		for (String source : List.of("SARAMIN", "WORK24", "ALIO")) {
			assertThat(count("select count(*) from job_posting where status = 'OPEN' and source = '" + source + "'"))
					.as(source).isGreaterThanOrEqualTo(10);
		}
		assertThat(jdbc.queryForList("""
				select c.code from job_category c left join job_posting p on p.job_category_id = c.id and p.status = 'OPEN'
				group by c.code having count(p.id) < 5""", String.class)).as("직무별 5건 이상").isEmpty();
		assertThat(jdbc.queryForList("""
				select s.name from region s where s.parent_id is null and not exists (
				  select 1 from job_posting p join region r on r.id = p.region_id
				  where p.status = 'OPEN' and (r.id = s.id or r.parent_id = s.id))""", String.class))
				.as("모든 시도").isEmpty();
		assertThat(jdbc.queryForList("""
				select t.name from tech_stack t left join job_posting_tech_stack j on j.tech_stack_id = t.id
				left join job_posting p on p.id = j.job_posting_id and p.status = 'OPEN'
				group by t.name having count(p.id) < 2""", String.class)).as("기술별 2건 이상").isEmpty();
		for (String career : List.of("NEW", "EXPERIENCED", "ANY")) {
			assertThat(count("select count(*) from job_posting where status = 'OPEN' and career_type = '" + career + "'"))
					.as(career).isGreaterThanOrEqualTo(20);
		}
		assertThat(count("select count(*) from job_posting where status = 'CLOSED'")).isPositive();
		assertThat(count("select count(*) from job_posting where closes_at is null")).isPositive();
		assertThat(count("select count(*) from job_posting where region_id is null")).isPositive();
		assertThat(count("select count(*) from job_posting where job_category_id is null")).isZero();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"careerType=NEW&region=11000&techStacks=Java,Spring Boot",
			"careerType=EXPERIENCED&region=11000&techStacks=Java,Spring Boot",
			"careerType=NEW&region=11000&techStacks=React,TypeScript",
			"careerType=EXPERIENCED&region=41000&jobCategory=BACKEND",
			"jobCategory=FRONTEND&region=11000", "keyword=백엔드&region=11000", "jobCategory=IT" })
	void commonSearchesAreNotEmpty(String query) throws Exception {
		var request = get("/api/v1/jobs");
		for (String pair : query.split("&")) {
			request.param(pair.split("=")[0], pair.split("=")[1]);
		}
		mvc.perform(request).andExpect(jsonPath("$.totalElements", org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
	}

	@Test
	void marksDemoAndRefusesCollection() throws Exception {
		mvc.perform(get("/api/v1/filters")).andExpect(jsonPath("$.demo").value(true));
		mvc.perform(post("/api/v1/admin/sync").header("X-Admin-Token", "test-admin-token"))
				.andExpect(status().isConflict());
		mvc.perform(post("/api/v1/admin/sync")).andExpect(status().isUnauthorized());
	}

	private static NormalizedJobPosting real(String sourceId) {
		return new NormalizedJobPosting(JobSource.SARAMIN, sourceId, "실제 공고 " + sourceId, "회사", List.of(), null, null,
				CareerType.ANY, null, null, null, null, null, null, "Java", Instant.now(), null, null, true);
	}

	/** 원천 식별자가 데모와 같은 모양이어도 실제 공고는 지우거나 덮어쓰지 않는다. */
	@Test
	void cleanupAndSeederNeverTouchRealPostings() {
		// DEMO-9999 는 시더가 쓰지 않는 번호, DEMO-001 은 시더 번호와 겹친다
		jdbc.execute("delete from job_posting");
		upsertService.upsert(List.of(real("12345"), real("DEMO-9999"), real("DEMO-001")));
		try {
			seeder.run(new DefaultApplicationArguments());
			NormalizedJobPosting collided = DemoData.postings(Instant.now()).getFirst();
			assertThat(collided.sourceId()).isEqualTo("DEMO-001");
			assertThat(jdbc.queryForObject("select count(*) from job_posting where demo and source = ? and source_id = ?",
					Integer.class, "SARAMIN", "DEMO-001")).isZero();

			new DemoCleanup(postings).run(new DefaultApplicationArguments());

			assertThat(jdbc.queryForList("select title from job_posting order by title", String.class))
					.containsExactly("실제 공고 12345", "실제 공고 DEMO-001", "실제 공고 DEMO-9999");
			assertThat(count("select count(*) from job_posting_tech_stack")).isEqualTo(3);
		}
		finally {
			jdbc.execute("delete from job_posting");
			seeder.run(new DefaultApplicationArguments());
		}
	}

	@Test
	void realCollectionTakesOverDemoRowWithSameKey() {
		jdbc.execute("delete from job_posting");
		seeder.run(new DefaultApplicationArguments());
		NormalizedJobPosting demo = DemoData.postings(Instant.now()).stream()
				.filter(p -> p.description() != null)
				.findFirst()
				.orElseThrow();
		try {
			upsertService.upsert(List.of(new NormalizedJobPosting(demo.source(), demo.sourceId(), "실제로 바뀐 공고", "회사",
					List.of(), null, null, CareerType.ANY, null, null, null, null, null, null, null, Instant.now(), null,
					null, true)));

			new DemoCleanup(postings).run(new DefaultApplicationArguments());

			assertThat(jdbc.queryForList("select title from job_posting where not demo and description is null",
					String.class)).containsExactly("실제로 바뀐 공고");
			assertThat(count("select count(*) from job_posting")).isEqualTo(1);
		}
		finally {
			jdbc.execute("delete from job_posting");
			seeder.run(new DefaultApplicationArguments());
		}
	}
}
