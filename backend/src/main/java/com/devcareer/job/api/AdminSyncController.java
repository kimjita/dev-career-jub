package com.devcareer.job.api;

import com.devcareer.job.domain.JobSource;
import com.devcareer.job.domain.SyncStatus;
import com.devcareer.job.sync.SyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.EnumSet;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 수동 수집. 인증은 {@link AdminTokenInterceptor} 가 한다. */
@RestController
@RequestMapping("/api/v1/admin")
class AdminSyncController {

	record SourceResult(JobSource source, SyncStatus status, int fetched, int inserted, int updated,
			String errorMessage) {
	}

	record SyncResponse(List<SourceResult> results, List<JobSource> skipped) {
	}

	private final SyncService syncService;

	private final boolean demo;

	AdminSyncController(SyncService syncService, @Value("${app.demo.enabled:false}") boolean demo) {
		this.syncService = syncService;
		this.demo = demo;
	}

	@PostMapping("/sync")
	@Operation(summary = "수집 즉시 실행 (끝날 때까지 기다린다)", security = @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN))
	SyncResponse sync(@RequestParam(required = false) JobSource source) {
		if (demo) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "데모 모드에서는 수집하지 않습니다.");
		}
		SyncService.Outcome outcome = syncService
				.sync(source == null ? EnumSet.allOf(JobSource.class) : EnumSet.of(source));
		if (outcome.alreadyRunning()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "수집이 이미 실행 중입니다.");
		}
		return new SyncResponse(outcome.runs().stream()
				.map(run -> new SourceResult(run.getSource(), run.getStatus(), run.getFetched(), run.getInserted(),
						run.getUpdated(), run.getErrorMessage()))
				.toList(), outcome.skipped());
	}
}
