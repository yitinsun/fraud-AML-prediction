# Agent governance (fraud-AML-prediction)

This repo is a gated SDLC for a unified fraud and AML (FRAML) platform.
`.assets/SDD-Structure.txt` is the control tree. Specs under `specs/` must
match that file, including checks C1–C12. Do not invent APIs, databases,
dependencies, ports, or coverage numbers.

Cursor skill loader: `.cursor/skills/framl-sdlc/SKILL.md` (opt-in).
Files under `specs/scenarios/` are evaluation indexes. They do not generate code.

## Before any work

1. Read `.assets/SDD-Structure.txt`.
2. Read `specs/greenfield/INSTRUCTIONS.md` and
   `specs/greenfield/ORCHESTRATION_MANIFEST.md`.
3. Use the other specs only for their role:
   - Product: `specs/greenfield/PRD.md`
   - Services: `specs/greenfield/SERVICE_CATALOG.md`
   - Design: `specs/greenfield/SYSTEM_DESIGN.md`
   - Tables: `specs/greenfield/DATA_MODEL.md`
   - Code behavior: `specs/greenfield/IMPLEMENTATION_BINDINGS.md`
   - Stack: `specs/greenfield/TECH_STACK.md`
   - Tests: `specs/greenfield/TESTING_PLAN.md`
   - Language: `specs/domain/glossary.md` and `specs/domain/typologies.md`
   - HTTP: `specs/contracts/openapi.yaml` (same paths and status codes as the PRD)
   - Events: `specs/contracts/asyncapi.yaml` and the three JSON schemas
   - Panel: `specs/frontend/PRD.md`, `DESIGN.md`, `TECH_STACK.md`, `TESTING_PLAN.md`
4. Industry context sits in `.assets/fraud-AML-prediction-0.md`,
   `fraud-AML-prediction-1.md`, and `fraud-AML-prediction-2.md`.
   The substitution register in `SDD-Structure.txt` section 4 wins on this machine.
5. `specs/brownfield/01-security-deferred.md` describes a future version.
   Do not implement it in v1.

## Gate 2 lock

Do not create or edit `backend/**`, `jobs/**`, `frontend/package.json`, or
`frontend/src/**` until the workspace root contains `GATE2_APPROVAL.txt`
with a line `[APPROVED: HUMAN_ENGINEER_ID]`.

Allowed before approval: `specs/**`, `AGENTS.md`, `.cursor/rules/**`,
`.cursor/skills/**`, `.assets/**`, `docker-compose.yml`,
`SDLC_AUDIT_LOG.json`, `SDLC_METRICS.json`, `README.md`.

If the approval file is missing, refuse to implement and tell the operator
to write it (and optionally `git tag gate2-approved`).

## After approval

- Stage 3, all of the following before tests:
  - **3A** MySQL schema for database `framl` from `DATA_MODEL.md`
  - **3B** the ten Spring Boot modules under `backend/`
  - **3C** `jobs/streaming-features` (Flink 1.20.1) and `jobs/batch-graph` (Spark 3.5.3)
- Stage 4–5: `TESTING_PLAN.md`. From `backend/`, `mvn clean test`.
  JaCoCo line coverage ≥ 80% on each Spring module. No `@Disabled` / `@Ignore`.
  Max **3** repair retries, then Safe-Stop.
- The React panel is in the same implementation pass. It calls api-edge only and does not add APIs.
- Log every mutation in `SDLC_AUDIT_LOG.json`. Never write a password, token,
  or other secret into that log, `SDLC_METRICS.json`, or scenario Outputs.
  Name `DB_PASSWORD`; do not copy its value.

## High impact — stop and ask

Schema changes after Gate 2, a `pom.xml` dependency not listed in
`TECH_STACK.md`, a database other than MySQL 8 (H2 test scope excepted),
or lowering the 80% / mandatory test bar.

## Out of v1

Spring Security, OAuth2, OIDC, mTLS, RBAC, API keys, WAF, rate limits,
secret managers, SAR visibility separation, Flyway, ZooKeeper, Redis, and
any database besides MySQL 8.0. A real screening vendor waits for the
security version.
