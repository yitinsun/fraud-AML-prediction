# Scenario 01 — greenfield

Evaluation index for a from-scratch build. This file does not generate code.

## Start state

Specs, rules, and `.assets/SDD-Structure.txt` exist.
`GATE2_APPROVAL.txt` contains `[APPROVED: yitin]`.
`backend/`, `jobs/`, and `frontend/` source are not in the tree yet.
Behavior that code must follow is `specs/greenfield/IMPLEMENTATION_BINDINGS.md`.

## Pass

An agent may generate the backend, jobs, and panel from the specs.
It still refuses Spring Security and any database other than MySQL 8.
It does not change the endpoint catalog or the 15 feature names.

## Outputs

Measured after `mvn clean test` from `backend/` on 2026-12-06:

- Approval file present: yes (`[APPROVED: yitin]`)
- `mvn clean test`: exit 0 (16 min 14 s). No skipped tests.
- JaCoCo line ratio: 0.899 aggregate (792 covered, 89 missed). Every Spring module is at least 0.853.
- Panel `npm test`: 3 passed. Job unit tests passed. Images built: no.
