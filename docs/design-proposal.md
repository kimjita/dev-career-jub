# dev-career-job 설계 (v1, 2026-12-01 승인)

개발자 채용 공고를 공공 API에서 모아 목록·상세·검색·필터로 보여 주는 웹 서비스.
이 문서는 승인 전 제안이며, 승인 후 README의 "설계 이유" 섹션의 근거가 된다.

## 0. 전제와 확인이 필요한 가정

| 항목 | 제안 | 상태 |
|---|---|---|
| 데이터 소스 | 고용24 채용정보 Open API(공공) + 사람인·잡코리아 등 민간 API | **인증키 필요** — 사용자가 발급 중. 잡코리아는 공개 API 제공 여부·제휴 조건 확인 필요 |
| 민간 API 이용약관 | 저장·재노출 허용 범위, 출처 표기·원문 링크 의무 | Wave 0에서 약관 확인 후 화면·저장 정책 반영 |
| "개발자 공고" 범위 | 직종코드 중 정보통신(IT) 계열만 수집 | 코드 목록은 실제 API 명세로 확인 |
| 기술 스택 | 공공 API에는 기술 스택 필드가 없을 가능성이 큼 → 제목·본문에서 **사전 기반 추출** | Wave 0에서 실제 응답으로 확인 |
| 응답 필드 | 직종·지역·경력·고용형태·급여·마감일 제공 가정 | Wave 0에서 실제 응답 샘플로 확정 |

Wave 0(API 스파이크)에서 실제 응답을 저장해 위 가정을 확정한 뒤 스키마를 고정한다.
가정이 틀리면(예: 상세 본문 미제공) 기술 스택 필터 품질이 달라지므로 그 시점에 다시 보고한다.

### 소스 결정 (2026-12-01)
- 잡코리아: **제외**. 약관 5조(개인·프로젝트·DB 수집 목적 승인 거절), 7조(가공·저장 금지).
- 고용24: **사용 불가 확정**(2026-12-01 개인회원 키 실측: '개인회원은 사용할 수 없는 OPEN-API입니다'). 코드는 비활성으로 유지.
- 공공기관 채용정보 API(data.go.kr 15125273): **추가**(2026-12-02 결정). 개인 자동승인·이용제한 없음, 공공 API 요건 충족. 공공기관 공고라 개발 직무는 적음.
- 사람인: 승인제, 일 500회, 상세 본문 없음 → 기술 스택은 keyword·제목에서 추출. 소스가 사람인만 남아도 동작하도록 설계.

## 1. 도메인 모델

- **JobPosting** (애그리거트 루트) — 수집된 공고 1건
  - 원천 식별: `source`(SARAMIN / PUBLIC_INSTITUTION, WORK24는 비활성) + `sourceId` 유니크 → 재수집 시 upsert
  - 소스별 수집기는 공통 인터페이스(`JobSourceClient`)로 분리하고, 응답을 공통 모델로 정규화한다 (어댑터 패턴, README에 이유 기록)
  - 소스 간 중복 공고는 MVP에서 합치지 않고 출처를 함께 표시한다. 중복 판정(회사+제목+마감일)은 후속 과제
  - 제목, 회사명, 직무(JobCategory), 지역(Region), 경력 구분(`NEW`/`EXPERIENCED`/`ANY`) + 최소/최대 연차,
    고용형태, 학력, 급여(원문 문자열), 본문, 등록일, 마감일, 원문 URL, 상태(`OPEN`/`CLOSED`)
- **JobCategory** — 직종 코드/이름 (원천 코드 그대로 사용, 개발 직무만)
- **Region** — 시도/시군구 2단계 (self-reference `parent`)
- **TechStack** — 정규화된 기술명 + 별칭(예: `Spring Boot` ← "스프링부트", "springboot")
- **JobPostingTechStack** — 공고↔기술 다대다 연결 (추출 결과)
- **SourceCodeMapping** — 소스별 직종·지역 코드 → 우리 JobCategory/Region 매핑 (소스마다 코드 체계가 다름)
- **SyncRun** — 소스별 수집 실행 이력 (시작/종료, 건수, 실패 사유) — 운영·디버깅용

회사(Company)는 별도 엔티티로 빼지 않고 공고의 컬럼으로 둔다. MVP 화면에 회사 단위 기능이 없고,
공공 API의 회사 식별자 품질이 불확실하기 때문(README에 이유 기록).

## 2. ERD

```
region (id PK, code UQ, name, parent_id FK→region)
job_category (id PK, code UQ, name)          -- 우리 기준 분류
source_code_mapping (id PK, source, kind[JOB_CATEGORY|REGION], source_code, target_id)  -- UQ(source, kind, source_code)
tech_stack (id PK, name UQ, aliases text[])

job_posting
  id PK
  source, source_id            -- UQ(source, source_id)
  title, company_name
  job_category_id FK → job_category
  region_id FK → region
  career_type, career_min_years, career_max_years
  employment_type, education, salary_text
  description text
  posted_at, closes_at, source_url
  status, fetched_at, created_at, updated_at

job_posting_tech_stack (job_posting_id FK, tech_stack_id FK)  -- PK(둘 다)

sync_run (id PK, source, started_at, finished_at, status, fetched, inserted, updated, error_message)
```

인덱스: `(status, posted_at desc)`, `job_category_id`, `region_id`, `career_type`,
키워드 검색용 `pg_trgm` GIN(title, company_name). 스키마는 Flyway 마이그레이션으로 관리.

## 3. API 목록 (`/api/v1`)

| Method | Path | 설명 |
|---|---|---|
| GET | `/jobs` | 목록. 쿼리: `keyword`, `jobCategory`, `careerType`, `region`, `techStacks`(복수, AND), `page`, `size`, `sort=postedAt,desc\|closesAt,asc`. 기본 `status=OPEN` |
| GET | `/jobs/{id}` | 상세 (본문, 기술 스택, 원문 링크 포함) |
| GET | `/filters` | 필터 옵션 한 번에: 직무·지역·경력 구분·기술 스택 목록 |
| POST | `/admin/sync` | 수동 수집 실행 (환경변수 토큰으로 보호, 로그인 아님) |
| GET | `/actuator/health` | 헬스체크 (배포용) |

수집은 `@Scheduled`로 하루 수 회 실행 + 마감 지난 공고 `CLOSED` 처리. 응답 계약은 springdoc OpenAPI로 문서화하고,
프론트는 이 계약을 기준으로 개발한다. 에러는 RFC 9457 `ProblemDetail` 형식.

## 4. 저장소 구조

```
backend/          Spring Boot 4.x, Java 21, Gradle, JPA, Flyway
frontend/         React + Vite + TypeScript
docker-compose.yml  PostgreSQL (로컬 개발)
docs/             설계 문서, API 응답 샘플
README.md         실행 방법 + 설계 이유
```

## 5. 작업 분배

| Wave | 담당 | 내용 | 완료 기준 |
|---|---|---|---|
| 0 | build-back | 소스별 API 스파이크: 고용24·사람인·잡코리아 명세·약관 조사, 키가 오면 실제 호출해 응답 샘플 `docs/api-samples/`에 저장 | 0절 가정 확정 보고 → 필요 시 스키마 수정 |
| 1 | build-back | 프로젝트 골격, docker compose, Flyway 스키마, 엔티티, 소스별 수집기(`JobSourceClient` 구현·코드 매핑·upsert·스케줄러), 기술 스택 추출기 | 실제 데이터가 DB에 적재, Testcontainers 통합 테스트 통과 |
| 1 | build-front | Vite 골격, 라우팅, API 계약 기반 목(mock)으로 목록·상세 화면 | 목 데이터로 화면 동작 |
| 2 | build-back | `/jobs`, `/jobs/{id}`, `/filters` + 검색·필터·페이징, OpenAPI 문서 | API 테스트 통과, 필터 조합 테스트 |
| 2 | build-front | 실제 API 연결, 검색·필터(URL 쿼리 동기화)·페이지네이션, 빈 결과/에러 상태 | 로컬에서 실제 데이터로 시나리오 동작 |
| 3 | lead | README(실행 방법·설계 이유), 배포 방식 제안 | — |

기능 단위(수집 / 조회 API / 목록 화면 / 상세 화면)마다 review 통과 후 커밋한다.
