package com.devcareer.job.domain;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

	Optional<JobPosting> findBySourceAndSourceId(JobSource source, String sourceId);

	boolean existsBySourceAndSourceIdAndDescriptionIsNotNull(JobSource source, String sourceId);

	@Modifying
	@Query("""
			update JobPosting p set p.status = com.devcareer.job.domain.JobStatus.CLOSED, p.updatedAt = :now
			where p.status = com.devcareer.job.domain.JobStatus.OPEN and p.closesAt < :now
			""")
	int closeExpired(Instant now);
}
