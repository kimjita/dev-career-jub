package com.devcareer.job.source;

import com.devcareer.job.domain.JobSource;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** 채용 소스 어댑터. 인증키가 없으면 비활성이며 수집에서 제외된다. */
public interface JobSourceClient {

	JobSource source();

	boolean isEnabled();

	/**
	 * 공고를 페이지 단위로 {@code sink} 에 넘긴다. 중간에 실패해도 이미 넘긴 페이지는 저장된다.
	 *
	 * @return 다음 증분 수집에 쓸 기준 시각. 증분 수집을 지원하지 않으면 null
	 * @throws JobSourceException 원천 호출 또는 응답 해석 실패
	 */
	Instant fetch(FetchRequest request, Consumer<List<NormalizedJobPosting>> sink);

	/**
	 * @param since     지난 성공 수집의 기준 시각. 첫 수집이면 null
	 * @param hasDetail 상세 본문을 이미 저장한 sourceId 인지 (상세 재호출 생략용)
	 */
	record FetchRequest(Instant since, Predicate<String> hasDetail) {
	}
}
