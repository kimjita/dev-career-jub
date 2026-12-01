package com.devcareer.job.demo;

import com.devcareer.job.source.NormalizedJobPosting;
import com.devcareer.job.sync.JobUpsertService;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** demo 프로필: 기동할 때와 하루 한 번 가상 공고를 갱신해 마감일이 지나 버리지 않게 한다. */
@Configuration(proxyBeanMethods = false)
@Profile("demo")
@EnableScheduling
class DemoSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);

	private final JobUpsertService upsertService;
	private final Clock clock;

	DemoSeeder(JobUpsertService upsertService, Clock clock) {
		this.upsertService = upsertService;
		this.clock = clock;
	}

	@Override
	public void run(ApplicationArguments args) {
		seed();
	}

	@Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
	void seed() {
		List<NormalizedJobPosting> postings = DemoData.postings(clock.instant().truncatedTo(ChronoUnit.HOURS));
		upsertService.upsertDemo(postings);
		log.info("데모 공고 {}건 적재 (모두 가상 데이터)", postings.size());
	}
}
