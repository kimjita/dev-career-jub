package com.devcareer.job.source;

/** 메시지는 로그와 sync_run 에 남으므로 인증키를 담지 않는다. */
public class JobSourceException extends RuntimeException {

	public JobSourceException(String message) {
		super(message);
	}
}
