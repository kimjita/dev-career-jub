package com.devcareer.job.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncRunRepository extends JpaRepository<SyncRun, Long> {

	Optional<SyncRun> findFirstBySourceAndStatusAndWatermarkIsNotNullOrderByStartedAtDesc(JobSource source,
			SyncStatus status);
}
