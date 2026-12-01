package com.devcareer.job.sync;

import com.devcareer.job.domain.JobPostingRepository;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.domain.SyncRun;
import com.devcareer.job.domain.SyncRunRepository;
import com.devcareer.job.domain.SyncStatus;
import com.devcareer.job.source.JobSourceClient;
import com.devcareer.job.source.JobSourceException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 활성 소스를 차례로 수집한다. 한 소스의 실패는 다른 소스에 영향을 주지 않는다. */
@Service
public class SyncService {

	private static final Logger log = LoggerFactory.getLogger(SyncService.class);

	private final List<JobSourceClient> clients;
	private final JobUpsertService upsertService;
	private final SyncRunRepository runs;
	private final JobPostingRepository postings;
	private final TransactionTemplate transaction;
	private final Clock clock;
	private final AtomicBoolean running = new AtomicBoolean();

	public SyncService(List<JobSourceClient> clients, JobUpsertService upsertService, SyncRunRepository runs,
			JobPostingRepository postings, TransactionTemplate transaction, Clock clock) {
		this.clients = clients;
		this.upsertService = upsertService;
		this.runs = runs;
		this.postings = postings;
		this.transaction = transaction;
		this.clock = clock;
	}

	/**
	 * @param skipped        인증키가 없어 건너뛴 소스
	 * @param alreadyRunning 다른 수집이 실행 중이라 아무것도 하지 않음
	 */
	public record Outcome(List<SyncRun> runs, List<JobSource> skipped, boolean alreadyRunning) {
	}

	/** @return 이번에 실행한 이력. 이미 실행 중이거나 활성 소스가 없으면 비어 있다 */
	public List<SyncRun> syncAll() {
		return sync(EnumSet.allOf(JobSource.class)).runs();
	}

	public Outcome sync(Set<JobSource> sources) {
		if (!running.compareAndSet(false, true)) {
			log.info("수집이 이미 실행 중이라 건너뜁니다");
			return new Outcome(List.of(), List.of(), true);
		}
		try {
			List<SyncRun> result = new ArrayList<>();
			List<JobSource> skipped = new ArrayList<>();
			for (JobSourceClient client : clients) {
				if (!sources.contains(client.source())) {
					continue;
				}
				if (client.isEnabled()) {
					result.add(sync(client));
				}
				else {
					log.info("{} 인증키가 없어 수집하지 않습니다", client.source());
					skipped.add(client.source());
				}
			}
			return new Outcome(result, skipped, false);
		}
		finally {
			running.set(false);
		}
	}

	private SyncRun sync(JobSourceClient client) {
		Instant since = runs.findFirstBySourceAndStatusAndWatermarkIsNotNullOrderByStartedAtDesc(client.source(),
						SyncStatus.SUCCESS)
				.map(SyncRun::getWatermark)
				.orElse(null);
		SyncRun run = runs.save(new SyncRun(client.source(), clock.instant()));
		try {
			Instant watermark = client.fetch(
					new JobSourceClient.FetchRequest(since,
							id -> postings.existsBySourceAndSourceIdAndDescriptionIsNotNullAndDemoFalse(client.source(), id)),
					batch -> {
						JobUpsertService.Result saved = upsertService.upsert(batch);
						run.count(batch.size(), saved.inserted(), saved.updated());
					});
			run.succeed(watermark, clock.instant());
			log.info("{} 수집 완료: fetched={} inserted={} updated={}", client.source(), run.getFetched(),
					run.getInserted(), run.getUpdated());
		}
		catch (JobSourceException e) {
			log.warn("{} 수집 실패: {}", client.source(), e.getMessage());
			run.fail(e.getMessage(), clock.instant());
		}
		catch (RuntimeException e) {
			log.error("{} 수집 실패", client.source(), e);
			run.fail(e.getClass().getSimpleName(), clock.instant());
		}
		return runs.save(run);
	}

	/** 마감일이 지난 공고를 CLOSED 로 바꾼다. */
	public int closeExpired() {
		return transaction.execute(status -> postings.closeExpired(clock.instant()));
	}
}
