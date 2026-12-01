package com.devcareer.job.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.source.work24.Work24Client;
import com.devcareer.job.source.work24.Work24Properties;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class Work24ClientTest {

	private static final String KEY = "secret-test-key";

	private static Work24Client client(String baseUrl, int maxDetailCalls) {
		return new Work24Client(new Work24Properties(KEY, baseUrl, 2, 100, maxDetailCalls, List.of("133200", "133301")),
				RestClient.builder());
	}

	private static StubServer server() {
		return new StubServer(uri -> StubServer.Reply.ok(
				StubServer.fixture(uri.getPath().endsWith("D01.do") ? "work24/detail.xml" : "work24/list.xml")));
	}

	private static List<NormalizedJobPosting> fetch(Work24Client client, boolean hasDetail) {
		List<NormalizedJobPosting> result = new ArrayList<>();
		client.fetch(new JobSourceClient.FetchRequest(null, id -> hasDetail), result::addAll);
		return result;
	}

	@Test
	void combinesListAndDetail() {
		try (StubServer server = server()) {
			NormalizedJobPosting posting = fetch(client(server.url(), 10), false).getFirst();

			assertThat(posting.sourceId()).isEqualTo("K0000000001");
			assertThat(posting.description()).contains("코틀린");
			assertThat(posting.keywords()).isEqualTo("자바,Spring");
			assertThat(posting.regionCode()).isEqualTo("11440");
			assertThat(posting.careerType()).isEqualTo(CareerType.EXPERIENCED);
			assertThat(posting.careerMinYears()).isEqualTo(2);
			assertThat(posting.salaryText()).isEqualTo("연봉 3600만원 ~ 4200만원");
			assertThat(posting.postedAt()).isEqualTo(OffsetDateTime.parse("2026-11-30T00:00:00+09:00").toInstant());
			assertThat(posting.closesAt()).isEqualTo(OffsetDateTime.parse("2026-12-30T23:59:59+09:00").toInstant());
			assertThat(server.requests.getFirst().getQuery()).contains("occupation=133200|133301", "callTp=L");
		}
	}

	@Test
	void skipsDetailCallWhenAlreadyStored() {
		try (StubServer server = server()) {
			NormalizedJobPosting posting = fetch(client(server.url(), 10), true).getFirst();

			assertThat(posting.description()).isNull();
			assertThat(posting.careerType()).isEqualTo(CareerType.EXPERIENCED);
			assertThat(server.requests).hasSize(1);
		}
	}

	@Test
	void defersNewPostingsBeyondDetailLimit() {
		try (StubServer server = server()) {
			assertThat(fetch(client(server.url(), 0), false)).isEmpty();
			assertThat(server.requests).hasSize(1);
		}
	}

	@Test
	void reportsPersonalMemberRejection() {
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(
				"<?xml version='1.0' encoding='UTF-8'?><GO24><error>개인회원은 사용할 수 없는 OPEN-API입니다.</error></GO24>"))) {
			assertThatThrownBy(() -> fetch(client(server.url(), 10), false))
					.isInstanceOf(JobSourceException.class)
					.hasMessageContaining("개인회원은 사용할 수 없는")
					.hasMessageNotContaining(KEY);
		}
	}

	@Test
	void skipsSingleDetailFailureButStopsOnRepeatedOnes() {
		String one = StubServer.fixture("work24/list.xml");
		String item = one.substring(one.indexOf("<wanted>"), one.indexOf("</wanted>") + "</wanted>".length());
		StringBuilder items = new StringBuilder();
		for (int i = 1; i <= 4; i++) {
			items.append(item.replace("K0000000001", "K000000000" + i));
		}
		String list = one.replace(item, items);
		String detail = StubServer.fixture("work24/detail.xml");
		try (StubServer server = new StubServer(uri -> !uri.getPath().endsWith("D01.do") ? StubServer.Reply.ok(list)
				: uri.getQuery().contains("K0000000002") ? new StubServer.Reply(500, "") : StubServer.Reply.ok(detail))) {
			assertThat(fetch(client(server.url(), 10), false)).extracting(NormalizedJobPosting::sourceId)
					.containsExactly("K0000000001", "K0000000003", "K0000000004");
		}
		try (StubServer server = new StubServer(uri -> !uri.getPath().endsWith("D01.do") ? StubServer.Reply.ok(list)
				: new StubServer.Reply(500, ""))) {
			assertThatThrownBy(() -> fetch(client(server.url(), 10), false)).hasMessageContaining("HTTP 500");
			assertThat(server.requests).hasSize(4);
		}
	}

	@Test
	void rejectsDoctype() {
		try (StubServer server = new StubServer(uri -> StubServer.Reply.ok(
				"<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><wantedRoot>&e;</wantedRoot>"))) {
			assertThatThrownBy(() -> fetch(client(server.url(), 10), false)).isInstanceOf(JobSourceException.class);
		}
	}
}
