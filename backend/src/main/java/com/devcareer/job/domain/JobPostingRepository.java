package com.devcareer.job.domain;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long>, JpaSpecificationExecutor<JobPosting> {

	/** 목록용. 단건 연관은 함께 읽고, 기술 스택은 {@code @BatchSize} 로 한 번에 읽는다. */
	@Override
	@EntityGraph(attributePaths = { "jobCategory", "region", "region.parent" })
	Page<JobPosting> findAll(Specification<JobPosting> spec, Pageable pageable);

	@EntityGraph(attributePaths = { "jobCategory", "region", "region.parent", "techStacks" })
	Optional<JobPosting> findDetailById(Long id);

	Optional<JobPosting> findBySourceAndSourceId(JobSource source, String sourceId);

	boolean existsBySourceAndSourceIdAndDescriptionIsNotNullAndDemoFalse(JobSource source, String sourceId);

	/** 연결된 기술 스택은 DB 의 on delete cascade 로 함께 지워진다. */
	@Transactional
	@Modifying
	@Query("delete from JobPosting p where p.demo = true")
	int deleteDemoPostings();

	@Modifying
	@Query("""
			update JobPosting p set p.status = com.devcareer.job.domain.JobStatus.CLOSED, p.updatedAt = :now
			where p.status = com.devcareer.job.domain.JobStatus.OPEN and p.closesAt < :now
			""")
	int closeExpired(Instant now);
}
