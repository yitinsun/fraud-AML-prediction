# FRAML platform — product requirements (v1)

Management baseline and the next implementation contract.
Control tree: `.assets/SDD-Structure.txt`. Narrative sources:
`.assets/fraud-AML-prediction-0.md`, `fraud-AML-prediction-1.md`,
`fraud-AML-prediction-2.md`.

v1 is an open lab build. It has no login. Security is
`specs/brownfield/01-security-deferred.md`.

## 1. Problem

Fraud controls and AML monitoring must see one payment, one entity, and one
case. Instant rails (FedNow, RTP, SEPA Instant) need a decision inside 75 ms.
Overnight batch AML is not the v1 hot path.

## 2. Users

- Payments operations, watching holds and releases.
- Fraud and AML investigators, working cases and SAR drafts.
- Model and typology owners, checking champion, shadow, and reason codes.
- Management, reading the command center. No privileged role is enforced in v1.

## 3. In scope

- Ingest an ISO 20022 `pacs.008` style payment event.
- Apply deterministic list and limit rules, then a versioned champion score.
- Return `ALLOW`, `STEP_UP_AUTH`, `HOLD_AND_CHALLENGE`, or `BLOCK`.
- Persist the feature snapshot, decision, and audit row in MySQL 8.
- Maintain party, device, UBO, graph, pKYC, case, and list data in MySQL 8.
- Update velocity features with Flink and structural graph scores with Spark.
- Operate the panel routes in section 10 of the control tree.

## 4. Out of scope

Anything in section 13 of `.assets/SDD-Structure.txt`, including authentication,
a second database, a live GNN runtime, and an LLM SAR writer.
`auto_draft_sar_dossier` in v1 fills a template from case fields.

## 5. Hot-path acceptance

`POST /v1/framl/score` accepts the payment event plus the feature object from
`specs/contracts/score-request.v1.schema.json`.

- Hard rule hit returns `BLOCK` and does not wait for the model.
- If champion scoring exceeds 50 ms, return `504` `SCORE_SLA` and persist
  `FRAML_SLA_FALLBACK` as specified in `IMPLEMENTATION_BINDINGS.md`.
- A successful body matches `score-response.v1.schema.json`.
- Champion version string is `framl-ensemble-v4.2.1`.
- Shadow version string is `framl-transformer-v5.0.0-rc2` and is not on the
  blocking path.

## 6. Endpoint catalog

Owners and operationIds match `SERVICE_CATALOG.md` and `openapi.yaml`.
Allowed status codes: `200`, `201`, `400`, `404`, `409`, `422`, `503`, `504`.
`504` is only `scorePayment` and `scoreChampion`. `503` is only `GET /health`
when MySQL is down. v1 does not return `401` or `403`.

| Method | Path | operationId | Owner |
| --- | --- | --- | --- |
| POST | /v1/framl/score | scorePayment | payment-gateway |
| GET | /v1/framl/decisions/{txId} | getDecision | payment-gateway |
| GET | /v1/framl/decisions | listDecisions | payment-gateway |
| POST | /v1/rules/evaluate | evaluateRules | rules-guardrail |
| GET | /v1/lists/sanctions | listSanctions | rules-guardrail |
| POST | /v1/lists/sanctions | createSanction | rules-guardrail |
| GET | /v1/lists/corridors | listCorridors | rules-guardrail |
| GET | /v1/features/{accountId}/snapshot | getSnapshot | feature-store |
| PUT | /v1/features/{accountId}/snapshot | putSnapshot | feature-store |
| POST | /v1/scoring/champion | scoreChampion | scoring |
| GET | /v1/scoring/models/{version}/coefficients | getCoefficients | scoring |
| GET | /v1/graph/entities/{entityId}/neighborhood | getNeighborhood | graph-intel |
| GET | /v1/graph/entities/{entityId}/hops | getHops | graph-intel |
| GET | /v1/graph/rings | listRings | graph-intel |
| GET | /v1/entities/{entityId} | getEntity | entity-resolution |
| POST | /v1/entities/resolve | resolveEntity | entity-resolution |
| GET | /v1/entities/{entityId}/ubos | listUbos | entity-resolution |
| POST | /v1/onboarding/assess | assessOnboarding | entity-resolution |
| POST | /v1/sessions/score | scoreSession | entity-resolution |
| GET | /v1/pkyc/{entityId}/rating | getRating | pkyc-risk |
| GET | /v1/pkyc/queue | listPkycQueue | pkyc-risk |
| POST | /v1/pkyc/{entityId}/rescore | rescorePkyc | pkyc-risk |
| GET | /v1/cases | listCases | case-investigation |
| POST | /v1/cases | openCase | case-investigation |
| GET | /v1/cases/{caseId} | getCase | case-investigation |
| POST | /v1/cases/{caseId}/dispositions | addDisposition | case-investigation |
| POST | /v1/cases/{caseId}/sar-draft | draftSar | case-investigation |
| GET | /v1/models | listModels | model-governance |
| GET | /v1/models/{version} | getModel | model-governance |
| POST | /v1/models/{version}/promote | promoteModel | model-governance |
| GET | /v1/audits/decisions/{txId} | getDecisionAudit | model-governance |
| GET | /v1/panel/command-center | panelCommandCenter | api-edge |
| GET | /v1/panel/pipeline-health | panelPipelineHealth | api-edge |
| GET | /v1/panel/latency-budget | panelLatencyBudget | api-edge |
| GET | /health | health | every Spring module |

`201` is for `createSanction`, `openCase`, and `resolveEntity` when a new row is
created. Other successful writes return `200`. `409` is a duplicate `tx_id` or
list key. `422` is a schema-valid body that fails a business rule (unknown
model version, empty SAR source case). `400` is malformed JSON. `404` is an
unknown id. `504` is only the score SLA.

## 7. Panel

The panel requirements are `specs/frontend/PRD.md`. It may call only the paths
in section 6, through api-edge.

## 8. Binding behavior

Code generation uses `IMPLEMENTATION_BINDINGS.md` for packages, table owners,
formulas, error bodies, and non-score JSON. It does not invent those.

## 9. Done for this stage

Gate 1 passes when section 6 and `specs/contracts/openapi.yaml` list the same
paths and operationIds, and when feature names in the score-request schema
match section 2 of `.assets/fraud-AML-prediction-2.md`.
