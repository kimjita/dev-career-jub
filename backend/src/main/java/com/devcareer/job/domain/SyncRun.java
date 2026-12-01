package com.devcareer.job.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** 소스별 수집 실행 이력. */
@Entity
public class SyncRun {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	private JobSource source;

	private Instant startedAt;

	private Instant finishedAt;

	@Enumerated(EnumType.STRING)
	private SyncStatus status;

	private int fetched;

	private int inserted;

	private int updated;

	private Instant watermark;

	@Column(columnDefinition = "text")
	private String errorMessage;

	protected SyncRun() {
	}

	public SyncRun(JobSource source, Instant startedAt) {
		this.source = source;
		this.startedAt = startedAt;
		this.status = SyncStatus.RUNNING;
	}

	public void count(int fetched, int inserted, int updated) {
		this.fetched += fetched;
		this.inserted += inserted;
		this.updated += updated;
	}

	public void succeed(Instant watermark, Instant now) {
		this.status = SyncStatus.SUCCESS;
		this.watermark = watermark;
		this.finishedAt = now;
	}

	public void fail(String errorMessage, Instant now) {
		this.status = SyncStatus.FAILED;
		this.errorMessage = errorMessage;
		this.finishedAt = now;
	}

	public Long getId() {
		return id;
	}

	public JobSource getSource() {
		return source;
	}

	public SyncStatus getStatus() {
		return status;
	}

	public int getFetched() {
		return fetched;
	}

	public int getInserted() {
		return inserted;
	}

	public int getUpdated() {
		return updated;
	}

	public Instant getWatermark() {
		return watermark;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public Instant getFinishedAt() {
		return finishedAt;
	}
}
