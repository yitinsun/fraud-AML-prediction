# Orchestration manifest

Stateful gates for the FRAML v1 spec and the later build. The React panel is
in the same implementation pass as the schema, the ten Spring modules, and
both jobs. It is not deferred until after Gate 4. Panel tests are `npm test`
in `frontend/` and sit outside the Maven Gate 4 bar.

## 1. Graph

```text
[1. REQUIREMENTS] -- Gate 1 --> [2. ARCHITECTURE] -- Gate 2 HITL --> [3. BUILD]
       ^                              |                                |
       |                              v                                v
       |                       [REPAIR <= 3] <-- Gate 4 fail -- [4-5. TEST]
       |                                                         |
       |                                                    Gate 4 pass
       |                                                         v
[7. RELEASE] <-- Gate 6 -- [6. CONTAINERS] <-- Gate 5 ------------+
       |
       +---- re-plan: PRD or SYSTEM_DESIGN changed mid-run --> Stage 1
```

## 2. Gates

### Gate 1

Every row in `PRD.md` section 6 exists in `specs/contracts/openapi.yaml`
with the same method, path, and operationId.

### Gate 2

Human writes `GATE2_APPROVAL.txt` containing `[APPROVED: HUMAN_ENGINEER_ID]`.
Until that line exists, stage 3 does not start. Optional git tag
`gate2-approved` is the rollback point.

### Gate 3

Schema, all ten Spring modules, and both jobs exist and compile.
A partial set does not pass.

### Gate 4

`mvn clean test` in `backend/` is green, nothing skipped, JaCoCo line
ratio ≥ 0.80 per module, no concatenated SQL, no new secret literals.

### Gate 5

Audit log and metrics exist. Compose file references `apache/kafka:3.8.0`
and does not publish port 3306. api-edge listens on 8080 and uses the host
MySQL database `framl`. No claim that images were built unless a human
recorded a real build.

### Gate 6

`specs/scenarios/01-greenfield.md` Outputs match files actually on disk
and numbers actually measured. Empty Outputs are a pass while the build
has not started. Invented coverage is a fail.

## 3. Repair

Maximum three retries for compile or test failures. Then Safe-Stop:
halt writes, keep specs, append a high-severity audit entry, do not start
stage 6.

## 4. Re-plan

Changing the endpoint catalog, feature names, topic names, or the MySQL-only
rule invalidates downstream hashes and returns the work to stage 1.

## 5. Autonomy

An agent may edit specs to repair a failed C1–C12 check.
An agent may not add a database, a security library, or a dependency outside
`TECH_STACK.md` without a human signature.
