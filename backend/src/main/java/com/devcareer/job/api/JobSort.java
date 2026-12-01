package com.devcareer.job.api;

import java.util.Arrays;
import java.util.Optional;
import org.springframework.data.domain.Sort;

public enum JobSort {

	/** 최신순 */
	POSTED_DESC("postedAt,desc", Sort.by(Sort.Order.desc("postedAt"), Sort.Order.asc("id"))),
	/** 마감 임박순. PostgreSQL 오름차순은 NULL(상시 채용)이 뒤에 온다 */
	CLOSES_ASC("closesAt,asc", Sort.by(Sort.Order.asc("closesAt"), Sort.Order.asc("id")));

	private final String parameter;
	private final Sort sort;

	JobSort(String parameter, Sort sort) {
		this.parameter = parameter;
		this.sort = sort;
	}

	Sort toSort() {
		return sort;
	}

	static Optional<JobSort> of(String parameter) {
		return Arrays.stream(values()).filter(v -> v.parameter.equals(parameter)).findFirst();
	}
}
