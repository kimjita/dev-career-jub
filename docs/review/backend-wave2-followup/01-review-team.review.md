# Wave2 backend follow-up review

**Disposition: PASS — both assigned backend findings are resolved in the reviewed working tree.** The new ownership marker and tests close the cleanup collision path, and the demo company labels now use numbered placeholders.

## Scope and evidence

- Reviewed V4, `DemoCleanup`, `DemoSeeder`/`DemoData`, `JobUpsertService`, `SyncService`, repository queries, and the related integration tests.
- `./gradlew clean test`: passed, 71 tests, 0 failures, 0 errors, 0 skipped.
- `git diff --check -- backend`: passed.
- The review assignment asked for only these changes and their regression coverage; no frontend code was changed in this follow-up.

## Prior findings

- **MEDIUM cleanup collision: resolved.** V4 adds a non-null `demo` marker with default false, and cleanup deletes only `demo = true`. The test inserts live SARAMIN rows with both a noncolliding `DEMO-9999` ID and a seeded-ID collision `DEMO-001`, then verifies both remain after seeding and cleanup. Demo rows use the same provider source IDs as before but are now explicitly marked.
- **LOW real-company sample names: resolved for backend data.** Names now use `(가상) 예시회사 NN` and `(가상) 예시공공기관 NN` rather than brand-like invented strings. This follow-up did not alter the frontend mock fixture; its separate `가온소프트` overlap is recorded in the frontend review.

## Import and ownership checks

- The demo seeder skips an existing non-demo row even when its `(source, source_id)` collides with a seed. The regression test checks that a real SARAMIN row is not marked demo, overwritten, or deleted by cleanup.
- When a real source import encounters a demo row with the same key, `JobUpsertService` avoids carrying forward the demo description, keywords, and employment type, replaces the tech-stack links from the real payload, and clears the demo marker. `realCollectionTakesOverDemoRowWithSameKey` exercises this branch and confirms the resulting row is real with no description. Code inspection confirms the other retained fields also start from the real payload rather than the demo row.
- Sync detail-presence checks now exclude demo rows, so a matching demo description cannot suppress fetching a live source’s details.

## Migration limitation

V4 initializes existing rows to `demo=false`; it does not infer demo ownership from the old `DEMO-*` ID pattern. Therefore a database that already contains rows seeded by the earlier unmarked implementation will retain them. The implementer reports the earlier version was never deployed and cleaned the local database manually; I did not independently inspect that database. Under that stated history, no deployed demo rows require backfill. Any database that did run the earlier seed should be checked and cleaned deliberately before switching off demo mode.
