# Backend Wave 0 + 1 review

**Disposition: PASS with one MEDIUM, nonblocking coverage limitation.** No MUST-FIX or HIGH defect found in the reviewed paths. The lead can proceed with the Wave 1 commit if the current Work24 result-window cap is accepted for this stage; resolve the coverage decision before relying on Work24 for broader ingestion.

## Finding

### MEDIUM — Work24 only ever ingests the first 1,000 matching rows

`Work24Client.fetch` starts at page 1 on every run, stops at `maxPages`, ignores `FetchRequest.since`, and returns a null watermark (`backend/src/main/java/com/devcareer/job/source/work24/Work24Client.java:69-80,123-127`). The configured values are 10 pages × 100 rows (`backend/src/main/resources/application.yml:26-32`). The official Work24 guide says `sortOrderBy=DESC` is registration-date descending and `startPage` is paginated; therefore, if more than 1,000 rows match the selected occupation codes, rows beyond that fixed window are never processed (`[Work24 채용정보 API guide](https://www.work24.go.kr/cm/e/a/0110/selectOpenApiSvcInfo.do?fullApiSvcId=000000000000000000000000000000)`).

Consequence: some valid Work24 jobs can be absent from the local search indefinitely. This is an intentional-looking bound but is not described in the project acceptance criteria. Before production use, either add a durable paging/coverage strategy that safely reaches later rows or explicitly accept and document a latest-1,000 coverage limit. This is nonblocking for the bounded Wave 1 scaffold because no acceptance rule requires exhaustive historical ingestion and the limit controls upstream calls.

## Reviewed paths

- Natural-key upsert uses `(source, sourceId)` and the schema enforces the same unique key (`JobUpsertService.java:63-70`; `V1__schema.sql:34-57`). Integration coverage confirms a re-sync updates the same row and preserves detail fields.
- Saramin incremental queries use `updated_min`, `sort=ua`, zero-based `start`, and advance the watermark to the greatest observed modification timestamp (`SaraminClient.java:55-100`). These agree with the [official Saramin job-search guide](https://oapi.saramin.co.kr/guide/job-search), and the client tests exercise the requested cursor values.
- Source errors are caught per source, allowing the next client to run; missing keys disable that client (`SyncService.java:43-58,73-94`; client `isEnabled` methods). Integration tests prove a Work24 rejection does not prevent Saramin rows from saving.
- Credential references are limited to environment-bound configuration; `SourceHttp` strips request URLs and causes from HTTP exceptions. Tests assert error messages omit the test key, and no repository `.env` file was present. `.env.example` is the only root environment file reported by the scoped filesystem check.
- Upsert derives `C` only from explicit `c언어`, and `Go` only from `golang` / `go언어`; there is no bare `R` alias. Longest-match overlap handling prevents JavaScript from also matching Java (`V2__reference_data.sql:375-408`; `TechStackExtractor.java:14-19,35-69`).
- Expired dated postings are set CLOSED during upsert and by the hourly cleanup query (`JobUpsertService.java:75-83`; `JobPostingRepository.java`), while open-ended deadlines remain null.
- Region resolution prioritizes source mappings, then Work24 codes, then source names; tests cover multi-region, province/city names, and unknown regions (`JobUpsertService.java:109-129`; `RegionResolverTest.java`).

## Validation and limits

- `cd backend && ./gradlew clean test` — passed, 21 tests, 0 failures/errors/skips.
- No valid provider keys or real API responses were available; the assignment explicitly excluded live-key validation and terms decisions. The tested parsing paths use local fixtures.
- The first sandbox run could not create Gradle's lock under `~/.gradle`; after the requested cache permission, the exact command completed successfully.
