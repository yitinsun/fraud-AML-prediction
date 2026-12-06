# Implementation instructions

Read `.assets/SDD-Structure.txt` before this file. This file is the stage order.
It does not authorize skipping Gate 2.

## Stage order

1. Requirements — `PRD.md` matches OpenAPI (check C1).
2. Architecture — `SYSTEM_DESIGN.md`, `DATA_MODEL.md`, `TECH_STACK.md`,
   `SERVICE_CATALOG.md` match the control tree (checks C2–C10).
3. Gate 2 is already satisfied by `GATE2_APPROVAL.txt` (`[APPROVED: yitin]`).
   Do not stop and do not ask for another approval.
4. Implement schema, Spring modules, Flink job, Spark job, compose, and the
   React panel from `IMPLEMENTATION_BINDINGS.md`. Do not invent formulas,
   ports, versions, or JSON fields.
5. `mvn clean test` in `backend/` under `TESTING_PLAN.md`.
6. `docker-compose.yml` starts only Kafka 3.8.0. MySQL is the host server.
7. Record measured results only. Do not write coverage before JaCoCo runs.

## Audit log

Append one JSON object per mutation to `SDLC_AUDIT_LOG.json`:

- `timestamp` (UTC, seconds)
- `stage`
- `action_taken`
- `upstream_dependency` (repo-relative path)
- `upstream_dependency_hash` (SHA-256 of that file)
- `rationale`

Never store `DB_PASSWORD` or any token value. Hashes must be computed, not guessed.
`SDLC_METRICS.json` coverage fields stay null until JaCoCo has produced them.

## Safe-Stop

After three failed test repairs, stop writing source. Do not start Docker work.
Do not mark scenario Outputs as complete.

## What not to generate

Do not add Spring Security or a second database. Gate 2 is already present,
so `backend/**`, `jobs/**`, `frontend/**`, and `docker-compose.yml` are in scope.
