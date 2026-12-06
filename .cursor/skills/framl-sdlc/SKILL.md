---
name: framl-sdlc
description: >-
  Runs the gated spec-first FRAML SDLC (Spring Boot 3.3.x, Java 21, Kafka
  3.8.0, MySQL 8, Flink, Spark, React panel). Use when implementing from
  specs/greenfield, or when the user mentions AGENTS.md, Gate 2, SDD-Structure,
  or the FRAML backend.
disable-model-invocation: true
---

# FRAML platform SDLC

Cursor loads this file when the skill is attached. Behavior lives in
`specs/greenfield/` and `.assets/SDD-Structure.txt`. Do not invent APIs,
databases, dependencies, or coverage.

## Instructions

1. Read `AGENTS.md` and `.assets/SDD-Structure.txt`.
2. Read `specs/greenfield/INSTRUCTIONS.md` and `ORCHESTRATION_MANIFEST.md`.
3. Read `PRD.md`, `SERVICE_CATALOG.md`, `SYSTEM_DESIGN.md`, `DATA_MODEL.md`,
   `TECH_STACK.md`, and `TESTING_PLAN.md` for their roles only.
4. Keep `specs/contracts/openapi.yaml` and `asyncapi.yaml` aligned with the PRD
   and with checks C1–C12.
5. Honor Gate 2: no `backend/**`, `jobs/**`, or `frontend/src/**` until
   `GATE2_APPROVAL.txt` contains `[APPROVED: …]`.
6. After approval, deliver schema, ten Spring modules, the Flink job, and the
   Spark job before `mvn clean test` from `backend/`.
7. Do not implement `specs/brownfield/01-security-deferred.md` in v1.
8. `specs/scenarios/` records evaluation. It does not generate code.
9. The React panel is in the same pass under `specs/frontend/`. It does not add APIs.
   Do not stop to ask. Gate 2 is already approved.
