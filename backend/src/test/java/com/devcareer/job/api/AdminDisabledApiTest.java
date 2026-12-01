package com.devcareer.job.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devcareer.job.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = { "app.sync.enabled=false", "app.admin.token=" })
@AutoConfigureMockMvc
class AdminDisabledApiTest {

	@Autowired
	MockMvc mvc;

	@Test
	void rejectsEverythingWhenTokenIsNotConfigured() throws Exception {
		mvc.perform(post("/api/v1/admin/sync")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/v1/admin/sync").header("X-Admin-Token", "")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/v1/admin/sync").header("X-Admin-Token", "anything"))
				.andExpect(status().isUnauthorized());
	}
}
