package com.devcareer.job.sync;

import static org.assertj.core.api.Assertions.assertThat;

import com.devcareer.job.TestcontainersConfiguration;
import com.devcareer.job.domain.JobPosting;
import com.devcareer.job.domain.JobPostingRepository;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.domain.JobStatus;
import com.devcareer.job.domain.SyncRun;
import com.devcareer.job.domain.SyncRunRepository;
import com.devcareer.job.domain.SyncStatus;
import com.devcareer.job.domain.TechStack;
import com.devcareer.job.source.StubServer;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/** 원천(목 서버) → 클라이언트 → upsert → DB 전체 경로. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.sync.enabled=false")
class SyncIntegrationTest {

	static final AtomicReference<String> saraminBody = new AtomicReference<>();
	static final AtomicReference<Boolean> work24Blocked = new AtomicReference<>();

	static final StubServer server = new StubServer(uri -> {
		if (uri.getPath().equals("/job-search")) {
			return StubServer.Reply.ok(saraminBody.get());
		}
		if (uri.getPath().equals("/list")) {
			return StubServer.Reply.ok(StubServer.fixture("alio/list.json"));
		}
		if (work24Blocked.get()) {
			return StubServer.Reply.ok("<GO24><error>개인회원은 사용할 수 없는 OPEN-API입니다.</error></GO24>");
		}
		return StubServer.Reply.ok(
				StubServer.fixture(uri.getPath().endsWith("D01.do") ? "work24/detail.xml" : "work24/list.xml"));
	});

	@DynamicPropertySource
	static void sources(DynamicPropertyRegistry registry) {
		registry.add("app.sources.saramin.base-url", server::url);
		registry.add("app.sources.saramin.api-key", () -> "test-key");
		registry.add("app.sources.work24.base-url", server::url);
		registry.add("app.sources.work24.api-key", () -> "test-key");
		registry.add("app.sources.alio.base-url", server::url);
		registry.add("app.sources.alio.api-key", () -> "test-key");
	}

	@AfterAll
	static void stop() {
		server.close();
	}

	@Autowired
	SyncService syncService;
	@Autowired
	JobPostingRepository postings;
	@Autowired
	SyncRunRepository runs;
	@Autowired
	TransactionTemplate transaction;
	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void reset() {
		jdbc.execute("truncate job_posting, sync_run cascade");
		saraminBody.set(StubServer.fixture("saramin/search.json"));
		work24Blocked.set(false);
		server.requests.clear();
	}

	private record Stored(String title, String category, String region, List<String> techStacks, JobStatus status,
			String description, String employmentType) {
	}

	private Stored stored(JobSource source, String sourceId) {
		return transaction.execute(tx -> {
			JobPosting p = postings.findBySourceAndSourceId(source, sourceId).orElseThrow();
			return new Stored(p.getTitle(), p.getJobCategory() == null ? null : p.getJobCategory().getCode(),
					p.getRegion() == null ? null : p.getRegion().getCode(),
					p.getTechStacks().stream().map(TechStack::getName).sorted().toList(), p.getStatus(),
					p.getDescription(), p.getEmploymentType());
		});
	}

	@Test
	void storesPostingsFromAllSources() {
		List<SyncRun> result = syncService.syncAll();

		assertThat(result).extracting(SyncRun::getStatus).containsOnly(SyncStatus.SUCCESS);
		assertThat(postings.count()).isEqualTo(5);
		Stored alio = stored(JobSource.ALIO, "700001");
		assertThat(alio.category()).isEqualTo("IT");
		assertThat(alio.region()).as("광주는 전남광주 시도").isEqualTo("12000");
		assertThat(alio.techStacks()).containsExactly("Java", "Linux", "PostgreSQL");
		assertThat(stored(JobSource.ALIO, "700002").region()).isNull();
		Stored backend = stored(JobSource.SARAMIN, "900001");
		assertThat(backend.category()).as("웹개발보다 백엔드 우선").isEqualTo("BACKEND");
		assertThat(backend.region()).isEqualTo("41135");
		assertThat(backend.techStacks()).containsExactly("JPA", "Java", "MySQL", "Spring Boot");
		assertThat(backend.status()).isEqualTo(JobStatus.OPEN);
		assertThat(stored(JobSource.SARAMIN, "900002").techStacks())
				.containsExactly("JavaScript", "React", "TypeScript");
		Stored work24 = stored(JobSource.WORK24, "K0000000001");
		assertThat(work24.category()).isEqualTo("SOFTWARE");
		assertThat(work24.region()).isEqualTo("11440");
		assertThat(work24.techStacks()).containsExactly("Java", "Kotlin", "Oracle", "Spring");
	}

	@Test
	void resyncUpdatesInPlaceAndKeepsDetail() {
		syncService.syncAll();
		Long id = postings.findBySourceAndSourceId(JobSource.SARAMIN, "900001").orElseThrow().getId();
		saraminBody.set(saraminBody.get()
				.replace("Spring Boot 백엔드 개발자", "Kotlin 백엔드 개발자")
				.replace("Java,SpringBoot,JPA,MySQL", "Redis"));
		server.requests.clear();

		List<SyncRun> second = syncService.syncAll();

		assertThat(postings.count()).isEqualTo(5);
		assertThat(second).allSatisfy(run -> {
			assertThat(run.getInserted()).isZero();
			assertThat(run.getUpdated()).isPositive();
		});
		assertThat(postings.findBySourceAndSourceId(JobSource.SARAMIN, "900001").orElseThrow().getId()).isEqualTo(id);
		assertThat(stored(JobSource.SARAMIN, "900001").techStacks()).containsExactly("Kotlin", "Redis");
		// 상세는 다시 부르지 않고, 저장된 본문과 상세 전용 값은 유지한다
		assertThat(server.requests).noneMatch(uri -> uri.getPath().endsWith("D01.do"));
		Stored work24 = stored(JobSource.WORK24, "K0000000001");
		assertThat(work24.description()).contains("코틀린");
		assertThat(work24.employmentType()).isEqualTo("기간의 정함이 없는 근로계약");
		assertThat(work24.techStacks()).containsExactly("Java", "Kotlin", "Oracle", "Spring");
		// 다음 증분 수집은 저장한 기준 시각부터
		assertThat(server.requests).filteredOn(uri -> uri.getPath().equals("/job-search"))
				.singleElement()
				.satisfies(uri -> assertThat(uri.getQuery()).contains("updated_min=1790002000", "sort=ua"));
	}

	@Test
	void failingSourceDoesNotBlockOthers() {
		work24Blocked.set(true);

		syncService.syncAll();

		assertThat(postings.count()).isEqualTo(4);
		assertThat(runs.findAll()).hasSize(3).anySatisfy(run -> {
			assertThat(run.getSource()).isEqualTo(JobSource.WORK24);
			assertThat(run.getStatus()).isEqualTo(SyncStatus.FAILED);
			assertThat(run.getErrorMessage()).contains("개인회원").doesNotContain("test-key");
			assertThat(run.getFinishedAt()).isNotNull();
		});
	}

	@Test
	void closesExpiredPostings() {
		syncService.syncAll();
		jdbc.update("update job_posting set closes_at = ? where source_id = '900001'",
				java.sql.Timestamp.from(Instant.now().minusSeconds(60)));

		assertThat(syncService.closeExpired()).isEqualTo(1);
		assertThat(stored(JobSource.SARAMIN, "900001").status()).isEqualTo(JobStatus.CLOSED);
		assertThat(stored(JobSource.SARAMIN, "900002").status()).isEqualTo(JobStatus.OPEN);
	}
}
