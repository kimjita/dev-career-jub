# Wave2 backend review

**Disposition: PASS WITH FOLLOW-UP FINDINGS.** The API, admin sync, and demo flows are implemented coherently and the requested backend suite passes. I found one conditional data-loss risk in demo cleanup and one demo-data naming concern. Neither is shown to affect current provider data, but the cleanup risk should be resolved or its identifier assumption proved before relying on it in a production database.

## Scope and evidence

- Reviewed the assigned backend and `.env.example` working-tree changes at HEAD `576bd22`. Frontend files were changing concurrently and were read only as the API contract reference.
- No mission/slice was declared for this checkout; the assigned qitem defined this review boundary.
- `./gradlew clean test`: passed, 70 tests, 0 failures, 0 errors, 0 skipped.
- `git diff --check`: passed.
- Compared API fields with `frontend/src/api/types.ts`.

## Findings

### MEDIUM — Demo cleanup can delete a real row with a reserved-looking provider ID

`backend/src/main/java/com/devcareer/job/demo/DemoCleanup.java:26` invokes a bulk delete matching `source_id LIKE 'DEMO-%'` across the whole `job_posting` table. The database natural key is `(source, source_id)` (`backend/src/main/resources/db/migration/V1__schema.sql:57`), and the source clients pass upstream IDs through as strings without rejecting this prefix. Therefore, if any live source returns a valid ID beginning `DEMO-`, the normal non-demo startup cleanup removes that real posting and its cascade-linked tech rows. The current test only inserts a SARAMIN row with ID `12345` before cleanup (`backend/src/test/java/com/devcareer/job/demo/DemoModeTest.java:112-126`), so it does not establish the absence of this collision.

This is a source-level, conditional data-loss path; I did not observe a current provider ID collision. Keep the demo ownership marker separate from provider IDs (or otherwise narrow cleanup to a discriminator the source clients cannot produce), and add a regression test with a real-source row whose ID shares the demo prefix. No acceptance rule was supplied that makes the unobserved collision a merge veto, so this is recorded as a follow-up rather than a confirmed production deletion.

### LOW — Sample company names overlap real businesses

The company list contains `가람테크` and the generated values expose them as `(가상) 가람테크`; an exact-name search finds multiple existing businesses using that name, including [GARAM](https://garam-tech.com/company/overview). The test verifies the `(가상)` marker is present, which makes the fixture explicit, but demo search results can still associate invented openings with an existing brand. Rename overlapping samples to distinct synthetic names if demo data is intended to avoid real-company name reuse.

## Checks that passed

- Search applies OPEN by default; NEW and EXPERIENCED include ANY; ANY matches only ANY; province codes include child regions; each requested tech stack adds an AND predicate. Sort choices are fixed and deterministic, with `closesAt ASC` using PostgreSQL's null-last order. Page defaults to 0/20 and bounds are validated.
- Response fields align with frontend names and nullability. `OffsetDateTime` values are serialized with a Seoul offset; page numbering is zero-based.
- The list fetch uses a count query plus batched tech-stack loading; tests assert three queries for a paged result and one for detail. Error tests cover 400, 404, 401, and 409 ProblemDetail responses.
- Admin auth uses `MessageDigest.isEqual`, rejects all requests when the configured token is empty, and does not log supplied tokens. `ADMIN_TOKEN` is blank in `.env.example` and blanked for Gradle test workers.
- Demo URLs point to provider homepages, not fabricated posting URLs, and company values are visibly prefixed `(가상)`.

## Deployment opinion: Swagger

Swagger and API docs are enabled in every profile. They document the public read API and the protected admin endpoint; admin calls remain guarded by the token interceptor. I see no security requirement in this change that requires disabling Swagger, so leaving it enabled is reasonable for this MVP. If production policy prefers a smaller discoverable surface, disable it in the production profile without changing API behavior.
