# Testing plan

No coverage number in this file is a measured result. `SDLC_METRICS.json`
stays null until `mvn clean test` has actually run.

## 1. Backend gate

From `backend/`:

- `mvn clean test` exits 0.
- Zero failures, zero skipped tests, no `@Disabled`, no `@Ignore`.
- JaCoCo line ratio ≥ 0.80 on every Spring module.
- Tests use the H2 MySQL-mode profile, not the machine's MySQL, unless an
  operator explicitly runs a local profile.

## 2. Required cases

- Score request schema rejects a missing `tx_id` with `400`.
- A sanctions exact hit returns `BLOCK` and does not require the champion.
- A body that matches the sample in `.assets/fraud-AML-prediction-2.md`
  (active call, pass-through ratio 0.97, mule score 0.89, account age 7)
  returns `HOLD_AND_CHALLENGE` and disposition `FRAML_APP_MULE_HIGH_RISK`.
- Duplicate `tx_id` returns `409`.
- Unknown case id returns `404`.
- Champion timeout path returns `504`.
- `decision.action` never leaves the four-value set.
- Feature upsert round-trips all 15 feature columns.
- SAR draft cites `feature_snapshot_id` and does not call an external model.
- `GET /health` returns `UP` when the context starts.

## 3. Jobs

- Flink job unit-tests the 1 hour count and 24 hour sum on a fixture stream.
- Spark job unit-tests hop distance `-1` when the path is longer than 4.
- Neither test starts a second database.

## 4. Contract

A test or a documented diff must show `openapi.yaml` paths equal `PRD.md`
section 6. Topic names must equal `asyncapi.yaml`.

## 5. Panel

See `specs/frontend/TESTING_PLAN.md`. Panel tests do not run inside `mvn`.

## 6. Retries

Three failed `mvn clean test` attempts, then Safe-Stop, as in
`ORCHESTRATION_MANIFEST.md`. Do not weaken the coverage bar to pass.
