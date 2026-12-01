package com.devcareer.job.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class TechStack {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String name;

	@JdbcTypeCode(SqlTypes.ARRAY)
	private String[] aliases;

	protected TechStack() {
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public List<String> getAliases() {
		return List.of(aliases);
	}
}
