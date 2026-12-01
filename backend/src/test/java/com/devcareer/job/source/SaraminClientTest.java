package com.devcareer.job.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.source.saramin.SaraminClient;
import com.devcareer.job.source.saramin.SaraminProperties;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class SaraminClientTest {

	private static final String KEY = "secret-test-key";

	private static SaraminClient client(String baseUrl, String key, int maxPages, int pageSize) {
		return new SaraminClient(new SaraminProperties(key, baseUrl, maxPages, pageSize), RestClient.builder());
	}

	private static List<NormalizedJobPosting> fetch(SaraminClient client, Instant since) {
		List<NormalizedJobPosting> result = new ArrayList<>();
		client.fetch(new JobSourceClient.FetchRequest(since, id -> false), result::addAll);
		return result;
	}

	@Test
	void disabledWithoutKey() {
		assertThat(client("http://unused", "", 1, 10).isEnabled()).isFalse();
		assertThat(client("http://unused", null, 1, 10).isEnabled()).isFalse();
		assertThat(client("http://unused", KEY, 1, 10).isEnabled()).isTrue();
	}

	@Test
	void normalizesResponseAndSkipsIncompletePosting() {
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(StubServer.fixture("saramin/search.json")))) {
			List<NormalizedJobPosting> postings = fetch(client(server.url(), KEY, 3, 110), null);

			assertThat(postings).extracting(NormalizedJobPosting::sourceId).containsExactly("900001", "900002");
			NormalizedJobPosting backend = postings.getFirst();
			assertThat(backend.companyName()).isEqualTo("가상테크");
			assertThat(backend.categoryCodes()).containsExactly("87", "84");
			assertThat(backend.careerType()).isEqualTo(CareerType.EXPERIENCED);
			assertThat(backend.careerMinYears()).isEqualTo(3);
			assertThat(backend.careerMaxYears()).isEqualTo(7);
			assertThat(backend.description()).isNull();
			assertThat(backend.regionName()).isEqualTo("경기 > 성남시 분당구");
			assertThat(backend.closesAt()).isEqualTo(Instant.ofEpochSecond(1893423599));
			NormalizedJobPosting frontend = postings.get(1);
			assertThat(frontend.companyName()).isEqualTo("예시소프트");
			assertThat(frontend.careerType()).isEqualTo(CareerType.NEW);
			assertThat(frontend.careerMinYears()).isNull();
			assertThat(frontend.regionCode()).isEqualTo("101010");
			assertThat(frontend.closesAt()).as("채용시 마감은 마감일 없음").isNull();
			assertThat(server.requests).hasSize(1);
			assertThat(server.requests.getFirst().getQuery()).contains("job_mid_cd=2", "sort=ud")
					.doesNotContain("updated_min");
		}
	}

	@Test
	void incrementalFetchAsksOldestFirstAndReturnsNewWatermark() {
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(StubServer.fixture("saramin/search.json")))) {
			Instant watermark = client(server.url(), KEY, 1, 110)
					.fetch(new JobSourceClient.FetchRequest(Instant.ofEpochSecond(1780000000), id -> false), batch -> {
					});

			assertThat(watermark).isEqualTo(Instant.ofEpochSecond(1790002000));
			assertThat(server.requests.getFirst().getQuery()).contains("sort=ua", "updated_min=1780000000");
		}
	}

	@Test
	void stopsAtMaxPagesAndWhenPageRepeats() {
		String body = StubServer.fixture("saramin/search.json").replace("\"total\": \"3\"", "\"total\": \"1000\"");
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(body))) {
			assertThat(fetch(client(server.url(), KEY, 5, 3), null)).hasSize(2);
			assertThat(server.requests).as("같은 페이지가 반복되면 멈춘다").hasSize(2);
		}
	}

	@Test
	void reportsApiErrorWithoutLeakingKey() {
		try (StubServer server = new StubServer(
				uri -> StubServer.Reply.ok("{\"code\":4,\"message\":\"일일 최대 요청 가능 횟수 초과\"}"))) {
			assertThatThrownBy(() -> fetch(client(server.url(), KEY, 1, 10), null))
					.isInstanceOf(JobSourceException.class)
					.hasMessageContaining("code=4")
					.hasMessageNotContaining(KEY);
		}
		try (StubServer server = new StubServer(uri -> new StubServer.Reply(307, ""))) {
			assertThatThrownBy(() -> fetch(client(server.url(), KEY, 1, 10), null))
					.hasMessageContaining("HTTP 307")
					.hasMessageNotContaining(KEY);
		}
		assertThatThrownBy(() -> fetch(client("http://127.0.0.1:1", KEY, 1, 10), null))
				.isInstanceOf(JobSourceException.class)
				.hasMessageNotContaining(KEY)
				.hasNoCause();
	}
}
