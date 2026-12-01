# Wave2 frontend review

**Disposition: PASS WITH ONE MEDIUM FINDING.** The API integration, navigation state, retry handling, and filter accessibility look sound in source, and the requested npm checks pass. The demo warning can disappear on a route where the successful content is still synthetic.

## Scope and evidence

- Reviewed the assigned 12 frontend working-tree changes at HEAD `576bd22`.
- `npm run build`: passed.
- `npm run lint`: passed.
- `npm test`: passed, 37 tests across two files.
- `git diff --check -- frontend`: passed.
- Reviewed the implementer’s browser scenario report in `qitem-20261201152032-64c06a24`. The author reports 60 core scenarios and 8 additional checks passed, but says the complete 60-case set was not rerun after the last CSS/retry changes; this review did not independently run a browser session.
- At the lead’s request, sampled the frontend mock company names. `frontend/src/api/mockData.ts:65,75` uses `가온소프트`; the official [Gaonsoft company site](https://www.gaonsoft.com/) confirms a real business with that exact name. These records are limited to `VITE_API_MODE=mock` (`frontend/src/api/index.ts`) and the mock filters set `demo: true`, so the page-level sample banner makes this a low-risk fixture concern; use a distinct made-up name if strict non-overlap is required.

## Finding

### MEDIUM — Successful demo content can render without the demo warning

`frontend/src/App.tsx:10-11` shows the banner only after `/filters` succeeds with `demo === true`. On a direct `/jobs/:id` load, `JobDetailPage` fetches the job independently and renders it when that request succeeds (`frontend/src/pages/JobDetailPage.tsx:35-42`); it does not render the filter request’s error state unless the job request itself also fails. Thus, if `/filters` fails while `/jobs/:id` succeeds, a synthetic posting is shown with no “실제 채용 공고가 아닙니다” warning and no retry control for filters. The same split can show list results without the banner; the list at least presents the filter error in its sidebar.

Because demo data is the only available data until provider keys are issued, this can lead users to mistake a synthetic opening for a real one. Render an explicit “data mode unavailable” warning or hold content until the mode is known; include a test for filters failing while a job/detail request succeeds.

## Checks that passed

- `useAsync` aborts stale requests and only accepts a settling response while its signal remains active; URL-keyed queries therefore do not allow an older response to overwrite the current filter result.
- React Router 8.5.3’s installed implementation confirms `useTransitions={false}` applies router state immediately without wrapping it in `React.startTransition`. This removes deferred URL/filter updates; the app’s current page size and simple route tree make the synchronous rendering tradeoff small. I found no navigation, scroll, or loading regression in the changed source.
- Bodyless 5xx errors receive a connection message; HTTP 400 detail IDs and 404s map to the not-found view. Retry of failed list/detail requests also retries filters when their current state is error; the filter sidebar has its own retry control.
- Filter controls retain native labels/fieldset/legend semantics. The new overflow container contains focusable checkboxes, so keyboard tab navigation can reach each option.

## Mock-data name check

The mock company sample `가온소프트` overlaps an existing software company name. The mock API is restricted to the mock development mode and advertises `demo: true`; the banner reduces user confusion when that mode is used. This check is informational and not a second merge-blocking finding.
