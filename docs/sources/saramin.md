# 사람인 채용정보 API

조사일 2026-12-01. 공식 문서 기준이며 **유효한 키로 호출한 적은 아직 없다.** 구현: `source/saramin/SaraminClient`.

## 결론
- 1순위 소스. 이용신청 → 승인 → 앱 등록 후 `access-key` 발급.
- **상세 본문 필드가 없다.** 기술 스택 필드도 따로 없다 → `keyword`(쉼표 구분)와 제목에서 사전 추출.

## 신청
- https://oapi.saramin.co.kr/join : 부서명/전공명, 전화번호, **API 사용할 곳 URL**, **이용목적(50자 이상)** 입력. 승인 후 로그인 → 앱 등록 → 키 확인.
- 개인정보 수집 항목에 "회사명/학교명"이 있다. 개인(비회사) 승인 기준은 공개돼 있지 않음(미확인).

## 호출
- `GET https://oapi.saramin.co.kr/job-search`, 인증은 쿼리 `access-key`, JSON 은 `Accept: application/json`.
- 주요 파라미터: `keywords`, `job_mid_cd`, `job_cd`, `loc_cd`, `job_type`, `edu_lv`, `published_min/max`, `updated_min/max`,
  `start`(0부터 페이지 번호), `count`(기본 10, 최대 110), `sort`(`pd` 게시일 역순, `ud` 최근수정순, `ua` 수정일순 등), `fields`.
- 한도: **일 500회**.

## 응답 필드 (`jobs.job[]`)
`id`, `url`, `active`(1 진행/0 마감), `company.name`(JSON 예시는 `company.detail.name`), `position.title`,
`position.location{code,name}`, `position.job-type`, `position.industry`, `position.job-mid-code`, `position.job-code{code,name}`,
`position.experience-level{code,min,max,name}`, `position.required-education-level`, `keyword`, `salary{code,name}`,
`posting-timestamp`, `modification-timestamp`, `opening-timestamp`, `expiration-timestamp`, `close-type{code}`.

## 코드 체계
- 경력: 0 무관, 1 신입, 2 경력, 3 신입/경력
- 마감 형식: 1 접수 마감일, 2 채용시, 3 상시, 4 수시 (1 외에는 마감일을 비운다)
- 직무: 상위 `2` = IT개발·데이터. 세부 예) 84 백엔드, 92 프론트엔드, 86 앱개발 — https://oapi.saramin.co.kr/guide/code-table5?mcode=2
  (문서의 XML 예시에는 상위 코드 22 가 나오지만 코드표는 2. 실제 키로 확인 필요)
- 지역: 1차 101000 서울 … 118000 세종, 2차 시군구 — https://oapi.saramin.co.kr/guide/code-table2 . 저장은 지역**명**으로 매칭한다.

## 오류
HTTP 200 + `{"code": N, "message": ...}`: 1 키 없음, 2 잘못된 키, 3 잘못된 파라미터, **4 일일 한도 초과**, 99 기타.
(2026-12-01 가짜 키 호출에서 code 2 응답 확인.)

## 이용 조건 (https://oapi.saramin.co.kr/caution , 이용신청 화면)
| 항목 | 확인 결과 |
|---|---|
| 호출 | 일 500회 |
| 권리 | "채용정보를 제공하는 범위 내에서 API 서비스를 사용할 수 있는 제한된 권리" |
| 금지 | 소스 코드 복제·수정·파생 제품, 서비스 재판매·이용요금, 이용자로부터 대가 수취, 사람인에 이익 대가 청구, 제공 주체·제휴 오인 |
| 출처 표기 | 소개 페이지: 사람인 제공 정보임을 명시. `Powered by <a href="http://www.saramin.co.kr" target="_blank">취업 사람인</a>` (문구 HTML 은 Context7 사본에서 확인) |
| 원문 링크 | 명시 조항은 확인 못 함. 본문이 없으므로 `url` 로 연결한다 |
| **저장(DB 보관)** | **위 두 페이지에는 허용·금지 조항이 없다** |
| **재노출** | 소개 페이지는 "맞춤형 채용정보 검색 사이트, 위젯, 매쉬업" 개발 용도를 안내. 별도 조항은 확인 못 함 |

확인하지 못한 것: 사람인 일반 회원 이용약관(자동 접근이 리다이렉트로 막힘). 저장 허용 여부를 확정하려면
이용목적에 "수집·저장해 검색 서비스로 보여 준다"고 적어 신청하거나 api@saramin.co.kr 에 문의한다.

서비스 반영: 화면에 출처 표기 + 원문 링크, 무료·비영리 운영, 마감 공고는 CLOSED 처리.
