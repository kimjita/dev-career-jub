package com.devcareer.job.api;

import com.devcareer.job.api.ApiModels.Filters;
import com.devcareer.job.api.ApiModels.JobDetail;
import com.devcareer.job.api.ApiModels.JobPage;
import com.devcareer.job.domain.CareerType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
class JobController {

	private static final int MAX_SIZE = 100;
	private static final int MAX_PAGE = 100_000;
	private static final int MAX_KEYWORD_LENGTH = 100;
	private static final int MAX_TECH_STACKS = 20;

	private final JobQueryService jobs;

	JobController(JobQueryService jobs) {
		this.jobs = jobs;
	}

	@GetMapping("/jobs")
	@Operation(summary = "진행 중인 공고 목록")
	JobPage list(
			@Parameter(description = "제목·회사명 부분 일치 (최대 100자)") @RequestParam(required = false) String keyword,
			@Parameter(description = "직무 코드 (/filters)") @RequestParam(required = false) String jobCategory,
			@Parameter(description = "NEW·EXPERIENCED 는 ANY 공고도 포함") @RequestParam(required = false) CareerType careerType,
			@Parameter(description = "지역 코드. 시도 코드는 하위 시군구 포함") @RequestParam(required = false) String region,
			@Parameter(description = "기술 스택 이름, 콤마 구분. 모두 만족") @RequestParam(required = false) List<String> techStacks,
			@Parameter(description = "0부터") @RequestParam(defaultValue = "0") int page,
			@Parameter(description = "1~100") @RequestParam(defaultValue = "20") int size,
			@Parameter(schema = @Schema(allowableValues = { "postedAt,desc", "closesAt,asc" }))
			@RequestParam(defaultValue = "postedAt,desc") String sort) {
		require(page >= 0 && page <= MAX_PAGE, "page 는 0 이상 " + MAX_PAGE + " 이하여야 합니다");
		require(size >= 1 && size <= MAX_SIZE, "size 는 1 이상 " + MAX_SIZE + " 이하여야 합니다");
		String trimmed = blankToNull(keyword);
		require(trimmed == null || (trimmed.length() <= MAX_KEYWORD_LENGTH && trimmed.indexOf('\0') < 0),
				"keyword 는 " + MAX_KEYWORD_LENGTH + "자 이하의 문자열이어야 합니다");
		List<String> stacks = techStacks == null ? List.of()
				: techStacks.stream().map(String::strip).filter(s -> !s.isEmpty()).distinct().toList();
		require(stacks.size() <= MAX_TECH_STACKS, "techStacks 는 " + MAX_TECH_STACKS + "개까지입니다");
		require(noNul(jobCategory) && noNul(region) && stacks.stream().allMatch(JobController::noNul),
				"허용되지 않는 문자가 있습니다");
		JobSort order = JobSort.of(sort)
				.orElseThrow(() -> badRequest("sort 는 postedAt,desc 또는 closesAt,asc 여야 합니다"));
		return jobs.search(new JobSearchCondition(trimmed, blankToNull(jobCategory), careerType, blankToNull(region),
				stacks), page, size, order);
	}

	@GetMapping("/jobs/{id}")
	@Operation(summary = "공고 상세 (마감 공고 포함)")
	JobDetail detail(@PathVariable long id) {
		return jobs.find(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "공고를 찾을 수 없습니다."));
	}

	@GetMapping("/filters")
	@Operation(summary = "필터 선택지")
	Filters filters() {
		return jobs.filters();
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	/** PostgreSQL 은 NUL 문자를 받지 못한다. */
	private static boolean noNul(String value) {
		return value == null || value.indexOf('\0') < 0;
	}

	private static void require(boolean condition, String message) {
		if (!condition) {
			throw badRequest(message);
		}
	}

	private static ResponseStatusException badRequest(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}
}
