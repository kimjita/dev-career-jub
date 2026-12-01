package com.devcareer.job.sync;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty(name = "app.sync.enabled")
class SyncScheduler {

	private final SyncService syncService;
	private final Environment environment;

	SyncScheduler(SyncService syncService, Environment environment) {
		this.syncService = syncService;
		this.environment = environment;
	}

	@Scheduled(cron = "${app.sync.cron}", zone = "${app.sync.zone}")
	void sync() {
		syncService.syncAll();
	}

	@Scheduled(cron = "${app.sync.close-cron}", zone = "${app.sync.zone}")
	void closeExpired() {
		syncService.closeExpired();
	}

	@EventListener(ApplicationReadyEvent.class)
	void onStartup() {
		syncService.closeExpired();
		if (environment.getProperty("app.sync.run-on-startup", Boolean.class, false)) {
			syncService.syncAll();
		}
	}
}
