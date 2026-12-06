# Panel testing plan

Run from `frontend/` with `npm test` after the package exists.
Do not claim a pass in `SDLC_METRICS.json` from this file.

## Cases

- Each route in `PRD.md` renders its heading without a login redirect.
- Command center renders four action labels and no fifth action.
- Interdiction filter hides `ALLOW`.
- Feature inspector prints all 15 feature names from the score-request schema.
- SAR panel shows the snapshot id returned by `draftSar`.
- Pipeline page lists ports 8080 through 8089.
- A 504 from score shows the SLA message and does not clear the form.
- Tests use a mocked `fetch`. They do not start MySQL or Kafka.

## Bar

The suite must be green. There is no JaCoCo bar on the panel.
Skipped tests fail the pass.
