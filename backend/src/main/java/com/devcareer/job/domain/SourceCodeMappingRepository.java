package com.devcareer.job.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceCodeMappingRepository extends JpaRepository<SourceCodeMapping, Long> {

	List<SourceCodeMapping> findBySourceAndKindAndSourceCodeIn(JobSource source, MappingKind kind,
			Collection<String> sourceCodes);
}
