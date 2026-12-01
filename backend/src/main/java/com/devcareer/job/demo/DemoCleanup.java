package com.devcareer.job.demo;

import com.devcareer.job.domain.JobPostingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** demo 를 끄고 기동하면 가상 공고(job_posting.demo)를 지워 실제 데이터와 섞이지 않게 한다. */
@Component
@Profile("!demo")
class DemoCleanup implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoCleanup.class);

	private final JobPostingRepository postings;

	DemoCleanup(JobPostingRepository postings) {
		this.postings = postings;
	}

	@Override
	public void run(ApplicationArguments args) {
		int removed = postings.deleteDemoPostings();
		if (removed > 0) {
			log.info("데모 모드가 꺼져 가상 공고 {}건을 지웠습니다", removed);
		}
	}
}
