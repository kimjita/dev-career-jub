package com.devcareer.job.api;

import com.devcareer.job.domain.CareerType;
import java.util.List;

/** 목록 검색 조건. null 이거나 비어 있으면 그 조건은 적용하지 않는다. */
public record JobSearchCondition(String keyword, String jobCategory, CareerType careerType, String region,
		List<String> techStacks) {
}
