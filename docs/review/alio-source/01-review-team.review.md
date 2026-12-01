# ALIO source addition review

**Disposition: PASS** — no material defects found in the assigned backend and frontend changes.

## Scope and evidence

- Reviewed the complete ALIO-related working tree changes in backend and frontend, plus the configuration, fixture, and migration changes requested by the handoff.
- Confirmed the official data.go.kr API page describes the `/list` endpoint, required `serviceKey`, `ncsCdLst`, `ongoingYn`, `numOfRows`, `pageNo`, and `result`/`totalCount` response fields: [ALIO API specification](https://www.data.go.kr/data/15125273/openapi.do).
- `./gradlew clean test`: passed, 25 tests across six suites.
- `npm run build`: passed.
- `npm run lint`: passed.
- `npm test`: passed, 29 tests across two files.
- `git diff --check`: passed.

## Review notes

- `AlioClient` requests NCS code `R600020` and ongoing postings, pages from 1 through the configured cap, stops on a short page or `totalCount`, and de-duplicates source IDs. The configured cap is 10 pages of 100 rows, or at most 10 list requests per sync. The existing schedule runs four syncs daily, so the scheduled path is capped at 40 ALIO calls/day, below the documented 1,000-call daily quota. (`backend/src/main/java/com/devcareer/job/source/alio/AlioClient.java:66`, `backend/src/main/resources/application.yml`)
- The client handles both direct rows and `item`-wrapped rows; required identity/title/company/date fields are checked; nullable salary and experience years remain null; malformed/non-HTTP source URLs are discarded; qualification and preference text is retained in the description. API errors are raised without including the configured service key. The fake-key tests cover encoded and raw key handling and error-message redaction.
- V3 only inserts the IT category and ALIO mapping. It has no destructive or rewriting statements, so it is additive for databases already at V1/V2 and is applied once by Flyway. (`backend/src/main/resources/db/migration/V3__alio_source.sql`)
- Provider keys are blank in `.env.example`; Gradle clears all three provider key environment variables for test workers. The repository `.env` is ignored and is not tracked; its contents were not read.
- Frontend source labeling includes ALIO. Existing null-safe rendering presents missing salary/career information as “정보 없음” and safely omits an absent/unsafe original link. ALIO mock coverage exercises these cases.

## Limits

The live ALIO service was not called because the review had no verified key available. This review establishes behavior from the official schema and local fixtures, not live-service compatibility or current provider data quality. The migration was reviewed as SQL and not applied to a separate legacy database during this review.

## Findings

None.
