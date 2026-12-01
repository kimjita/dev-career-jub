package com.devcareer.job.source;

import com.devcareer.job.domain.CareerType;
import com.devcareer.job.domain.JobSource;
import java.time.Instant;
import java.util.List;

/**
 * 소스 응답을 정규화한 공통 모델. 코드 → 우리 분류 매핑과 기술 스택 추출은 저장 단계에서 한다.
 *
 * @param categoryCodes 원천 직종/직무 코드
 * @param regionCode    원천 지역 코드 (없으면 null)
 * @param regionName    원천 지역명, 예: "서울 &gt; 강남구" (없으면 null)
 * @param closesAt      마감일. 상시·채용시 마감이면 null
 * @param description   상세 본문. 제공하지 않는 소스는 null
 * @param keywords      원천 키워드 (쉼표 구분)
 * @param active        원천 기준 진행 중 여부
 */
public record NormalizedJobPosting(JobSource source, String sourceId, String title, String companyName,
		List<String> categoryCodes, String regionCode, String regionName, CareerType careerType,
		Integer careerMinYears, Integer careerMaxYears, String employmentType, String education, String salaryText,
		String description, String keywords, Instant postedAt, Instant closesAt, String sourceUrl, boolean active) {
}
