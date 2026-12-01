# Wave2 frontend follow-up review

**Disposition: PASS WITH ONE LOW ACCESSIBILITY FOLLOW-UP.** The prior demo-warning gap is resolved for both list and direct-detail routes; delayed loading warning cleanup and retry behavior are sound in source and covered by tests. Build, lint, and test all pass.

## Scope and evidence

- Reviewed `DataModeBanner`, its integration in `App`, the mock company fixture, and follow-up regression tests.
- `npm run build`: passed.
- `npm run lint`: passed.
- `npm test`: passed, 43 tests across two files.
- `git diff --check -- frontend`: passed.
- The implementation report says the browser suite was not rerun after the latest 1-second delay change. This review did not independently run a browser session; I verified the delayed/error states with the component and test source.

## Resolved findings

- **Prior MEDIUM — demo content without a mode warning: resolved.** The banner now has an explicit mode-unavailable message and retry button when `/filters` errors, on list and direct-detail routes. Loading shows the uncertain-mode warning after one second; failure is immediate. Tests cover `/filters` failing while content succeeds on both routes and retry returning to the demo banner.
- **Prior LOW — mock company overlap: resolved.** Mock names now use `(가상) 예시회사 01` through `13`, and the mock filter response advertises `demo: true`.
- Timer cleanup is explicit: the `SlowCheckBanner` effect returns `clearTimeout`, so a response or unmount before the delay prevents a stale state update. Tests cover response before/after the delay and immediate failure.

## Finding

### LOW — Dynamic mode warnings are not announced as live updates

`frontend/src/components/DataModeBanner.tsx:15-27,39-41` renders both the asynchronous failure warning and delayed “checking” warning with `role="note"`. A note is not a live region, so a screen-reader user already reading the page may not be notified when the mode becomes uncertain or when a demo warning arrives after `/filters` resolves. Use a polite live status for mode changes and an appropriate alert/status role for failure, while keeping the message visible.

This does not block the visual data warning or keyboard retry control; it is a low-severity accessibility improvement.

## Accepted behavior

The selected 1-second delay creates a short initial interval where content may render before the mode is confirmed. After that, the page warns that data may be synthetic; an error warns immediately. This matches the assigned behavior and avoids a brief “checking” flash when `/filters` responds promptly.
