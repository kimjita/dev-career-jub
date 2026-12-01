package com.devcareer.job.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class SourceCodeMapping {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	private JobSource source;

	@Enumerated(EnumType.STRING)
	private MappingKind kind;

	private String sourceCode;

	private Long targetId;

	protected SourceCodeMapping() {
	}

	public String getSourceCode() {
		return sourceCode;
	}

	public Long getTargetId() {
		return targetId;
	}
}
