package com.devcareer.job.api;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobSource;
import com.devcareer.job.domain.JobStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/** 응답 계약. 기준은 frontend/src/api/types.ts 다. */
public final class ApiModels {

	private ApiModels() {
	}

	public record CodeName(String code, String name) {
	}

	public record RegionNode(String code, String name, List<CodeName> children) {
	}

	public record JobSummary(long id, JobSource source, String title, String companyName,
			@Schema(nullable = true) CodeName jobCategory,
			@Schema(nullable = true, description = "시군구면 이름에 시도를 붙인다. 예: 서울 강남구") CodeName region,
			CareerType careerType, @Schema(nullable = true) Integer careerMinYears,
			@Schema(nullable = true) Integer careerMaxYears, List<String> techStacks, OffsetDateTime postedAt,
			@Schema(nullable = true, description = "상시·채용시 마감이면 null") OffsetDateTime closesAt) {
	}

	public record JobDetail(long id, JobSource source, String title, String companyName,
			@Schema(nullable = true) CodeName jobCategory, @Schema(nullable = true) CodeName region,
			CareerType careerType, @Schema(nullable = true) Integer careerMinYears,
			@Schema(nullable = true) Integer careerMaxYears, List<String> techStacks, OffsetDateTime postedAt,
			@Schema(nullable = true) OffsetDateTime closesAt, @Schema(nullable = true) String employmentType,
			@Schema(nullable = true) String education, @Schema(nullable = true) String salaryText,
			@Schema(nullable = true) String description, @Schema(nullable = true) String sourceUrl, JobStatus status) {
	}

	public record JobPage(List<JobSummary> content, int page, int size, long totalElements, int totalPages) {
	}

	public record Filters(List<CodeName> jobCategories, List<RegionNode> regions, List<CareerType> careerTypes,
			List<String> techStacks,
			@Schema(description = "true 면 모든 공고가 가상 데이터(demo 모드)") boolean demo) {
	}
}
