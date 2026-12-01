package com.devcareer.job.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.devcareer.job.domain.JobPostingRepository;
import com.devcareer.job.sync.JobUpsertService;
import java.time.Clock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** 시드는 demo 를 켰을 때만, 정리는 껐을 때만 동작한다. */
class DemoProfileTest {

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "default|false", "prod|false", "demo|true", "prod,demo|true" })
	void seederAndCleanupAreExclusive(String profiles, boolean demo) {
		new ApplicationContextRunner()
				.withBean(JobUpsertService.class, () -> Mockito.mock(JobUpsertService.class))
				.withBean(JobPostingRepository.class, () -> Mockito.mock(JobPostingRepository.class))
				.withBean(Clock.class, Clock::systemUTC)
				.withPropertyValues("spring.profiles.active=" + profiles)
				.withUserConfiguration(DemoSeeder.class, DemoCleanup.class)
				.run(context -> {
					assertThat(context.getBeansOfType(DemoSeeder.class)).hasSize(demo ? 1 : 0);
					assertThat(context.getBeansOfType(DemoCleanup.class)).hasSize(demo ? 0 : 1);
				});
	}
}
