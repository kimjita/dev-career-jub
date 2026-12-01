package com.devcareer.job.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.source.alio.AlioClient;
import com.devcareer.job.source.alio.AlioProperties;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class AlioClientTest {

	private static final String KEY = "abc+def/ghi==";

	private static AlioClient client(String baseUrl, String key, int pageSize) {
		return new AlioClient(new AlioProperties(key, baseUrl, 3, pageSize), RestClient.builder());
	}

	private static List<NormalizedJobPosting> fetch(AlioClient client) {
		List<NormalizedJobPosting> result = new ArrayList<>();
		client.fetch(new JobSourceClient.FetchRequest(null, id -> false), result::addAll);
		return result;
	}

	@Test
	void normalizesResponse() {
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(StubServer.fixture("alio/list.json")))) {
			List<NormalizedJobPosting> postings = fetch(client(server.url(), KEY, 100));

			assertThat(postings).extracting(NormalizedJobPosting::sourceId).containsExactly("700001", "700002");
			NormalizedJobPosting first = postings.getFirst();
			assertThat(first.categoryCodes()).containsExactly("R600002", "R600020");
			assertThat(first.careerType()).isEqualTo(CareerType.NEW);
			assertThat(first.description()).isEqualTo("[지원 자격]\nJava, PostgreSQL 활용 가능자\n\n[우대 내용]\n리눅스 운영 경험");
			assertThat(first.postedAt()).isEqualTo(OffsetDateTime.parse("2026-11-25T00:00:00+09:00").toInstant());
			assertThat(first.closesAt()).isEqualTo(OffsetDateTime.parse("2099-12-31T23:59:59+09:00").toInstant());
			assertThat(postings.get(1).sourceUrl()).as("http 가 아닌 주소는 버린다").isNull();
			assertThat(postings.get(1).description()).isNull();
			assertThat(server.requests).hasSize(1);
			assertThat(server.requests.getFirst().getRawQuery())
					.contains("ncsCdLst=R600020", "ongoingYn=Y", "serviceKey=abc%2Bdef%2Fghi%3D%3D");
		}
	}

	@Test
	void acceptsEncodedKeyWithoutDoubleEncoding() {
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(StubServer.fixture("alio/list.json")))) {
			fetch(client(server.url(), "abc%2Bdef%2Fghi%3D%3D", 100));

			assertThat(server.requests.getFirst().getRawQuery()).contains("serviceKey=abc%2Bdef%2Fghi%3D%3D");
		}
	}

	@Test
	void acceptsItemWrappedResultAndStopsWhenPageRepeats() {
		String body = "{\"totalCount\":50,\"result\":[{\"item\":{\"recrutPblntSn\":1,\"recrutPbancTtl\":\"t\","
				+ "\"instNm\":\"i\",\"pbancBgngYmd\":\"20261101\"}}]}";
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(body))) {
			assertThat(fetch(client(server.url(), KEY, 1))).hasSize(1);
			assertThat(server.requests).hasSize(2);
		}
	}

	@Test
	void reportsErrorsWithoutLeakingKey() {
		try (StubServer server = new StubServer(uri -> new StubServer.Reply(401, "{}"))) {
			assertThatThrownBy(() -> fetch(client(server.url(), KEY, 10)))
					.isInstanceOf(JobSourceException.class)
					.hasMessageContaining("HTTP 401")
					.hasMessageNotContaining("abc");
		}
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok("<OpenAPI_ServiceResponse/>"))) {
			assertThatThrownBy(() -> fetch(client(server.url(), KEY, 10))).hasMessageContaining("JSON 이 아닙니다");
		}
	}
}
