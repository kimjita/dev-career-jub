# 공공기관 채용정보 (재정경제부, ALIO)

조사일 2026-12-01. 공식 명세·코드정의서 v1.2 기준이며 **유효한 키로 호출한 적은 아직 없다.** 구현: `source/alio/AlioClient`.

## 신청
https://www.data.go.kr/data/15125273/openapi.do 에서 활용신청 (개발계정 자동승인, 일 1,000회. 운영계정은 심의).
마이페이지의 서비스키를 `.env` 의 `ALIO_API_KEY` 에 넣는다 (Encoding/Decoding 어느 쪽이든).

## 호출
- `GET https://apis.data.go.kr/1051000/recruitment/list` : `serviceKey`(필수), `resultType=json`, `ncsCdLst`, `ongoingYn`,
  `numOfRows`, `pageNo`(1부터), 그 외 `hireTypeLst`, `workRgnLst`, `recrutSe`, `pbancBgngYmd/EndYmd`, `recrutPbancTtl` 등
- `GET .../detail?sn=` : 첨부파일·전형 단계 (사용하지 않음)
- 실측: 키 없이 호출하면 HTTP 401 `SERVICE_KEY_IS_NULL`, 잘못된 키는 HTTP 403 (2026-12-01~02)

## 응답 필드 (`result[]`, `totalCount`)
`recrutPblntSn, recrutPbancTtl, instNm, ncsCdLst, ncsCdNmLst, workRgnLst, workRgnNmLst, hireTypeLst, hireTypeNmLst,
acbgCondLst, acbgCondNmLst, recrutSe, recrutSeNm, recrutNope, aplyQlfcCn, prefCn, prefCondCn, disqlfcRsn,
scrnprcdrMthdExpln, pbancBgngYmd, pbancEndYmd(YYYYMMDD), ongoingYn, srcUrl`

## 코드
- NCS 대분류: **R600020 정보통신** (수집 대상)
- 채용구분: R2010 신입, R2020 경력, R2030 신입+경력, R2040 외국인 전형
- 근무지: R3010 서울 … R3026 세종, R3030 해외 (저장은 지역명으로 매칭, 시도까지만 제공)
- 고용형태: R1010 정규직 … R1070 청년인턴(채용형)

## 정규화
- 본문: 지원 자격 + 우대 내용 + 우대 조건 + 전형 방법. 직무기술서는 대개 첨부파일이라 기술 스택 추출 결과가 적을 수 있다.
- 직무: 세부 직무를 알 수 없어 `정보통신(IT)` 하나로 분류. NCS 가 여러 개인 통합 채용 공고도 포함되므로 비개발 공고가 섞인다.
- 급여·경력 연차 없음.

## 이용 조건
이용허락범위 **제한 없음**, 무료 (공공데이터포털 표기). 원문 링크(`srcUrl`)를 함께 보여 준다.
