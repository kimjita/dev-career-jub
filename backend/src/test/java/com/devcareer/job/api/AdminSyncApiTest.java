package com.devcareer.job.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devcareer.job.TestcontainersConfiguration;
import com.devcareer.job.source.StubServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = { "app.sync.enabled=false", "app.admin.token=test-admin-token" })
@AutoConfigureMockMvc
class AdminSyncApiTest {

	static final StubServer server = new StubServer(
			uri -> StubServer.Reply.ok(StubServer.fixture("alio/list.json")));

	@DynamicPropertySource
	static void sources(DynamicPropertyRegistry registry) {
		registry.add("app.sources.alio.base-url", server::url);
		registry.add("app.sources.alio.api-key", () -> "test-key");
		registry.add("app.sources.saramin.api-key", () -> "");
		registry.add("app.sources.work24.api-key", () -> "");
	}

	@AfterAll
	static void stop() {
		server.close();
	}

	@Autowired
	MockMvc mvc;

	@Test
	void rejectsMissingOrWrongTokenBeforeAnythingElse() throws Exception {
		server.requests.clear();
		for (var request : java.util.List.of(post("/api/v1/admin/sync"),
				post("/api/v1/admin/sync").header("X-Admin-Token", "wrong"),
				post("/api/v1/admin/sync").header("X-Admin-Token", ""),
				post("/api/v1/admin/sync?source=NOPE"))) {
			mvc.perform(request)
					.andExpect(status().isUnauthorized())
					.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		}
		org.assertj.core.api.Assertions.assertThat(server.requests).isEmpty();
	}

	@Test
	void runsEnabledSourcesAndReportsSkipped() throws Exception {
		mvc.perform(post("/api/v1/admin/sync").header("X-Admin-Token", "test-admin-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.results[*].source", contains("ALIO")))
				.andExpect(jsonPath("$.results[0].status").value("SUCCESS"))
				.andExpect(jsonPath("$.results[0].fetched").value(2))
				.andExpect(jsonPath("$.skipped", containsInAnyOrder("SARAMIN", "WORK24")));
	}

	@Test
	void runsOnlyRequestedSource() throws Exception {
		mvc.perform(post("/api/v1/admin/sync?source=SARAMIN").header("X-Admin-Token", "test-admin-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.results", empty()))
				.andExpect(jsonPath("$.skipped", contains("SARAMIN")));
		mvc.perform(post("/api/v1/admin/sync?source=NOPE").header("X-Admin-Token", "test-admin-token"))
				.andExpect(status().isBadRequest());
	}
}
