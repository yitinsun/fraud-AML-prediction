# System design (v1)

Implements the control tree on one machine: MySQL 8.0, Kafka 3.8.0 (KRaft),
ten Spring Boot 3.3.5 services, one Flink job, one Spark job, and a React panel
that talks only to api-edge.

## 1. Substitution

| Industry note | This design |
| --- | --- |
| Key-value feature store | `feature_snapshot` in MySQL |
| Lakehouse audit | `decision_audit` in MySQL |
| Graph database | `graph_node` and `graph_edge` |
| Live GNN | Spark writes `gnn_mule_embedding_score` |
| LLM SAR | template `sar_draft` from case fields |

## 2. Hot path

payment-gateway receives `POST /v1/framl/score`. Full order is
`IMPLEMENTATION_BINDINGS.md` section 13.

1. Reject malformed JSON (`400`), a non-positive amount (`422`), or a
   duplicate `tx_id` (`409`) before rules or scoring.
2. Take features from the request when present; otherwise the latest snapshot.
3. Insert `payment_event` and publish `framl.payments.inbound.v1`. A publish
   failure does not fail the score.
4. Call rules-guardrail. A rule `BLOCK` skips the champion and returns HTTP 200.
5. Otherwise call the scoring champion and wait 50 ms. Shadow bookkeeping
   must not add latency.
6. Map the champion using `IMPLEMENTATION_BINDINGS.md` sections 7 and 8.
   Store `decision`, publish `framl.decisions.audit.v1`, and return.
7. If `create_aml_case` is true, `POST /v1/cases` with a 20 ms wait. Failure
   of that call still returns the score. The case event name remains
   `framl.cases.opened.v1`.

Budget: 75 ms end to end. Champion wait cap: 50 ms, then HTTP `504` with
`FRAML_SLA_FALLBACK` stored, as in the bindings. The formula, bodies, and
package names live only in `IMPLEMENTATION_BINDINGS.md`.

## 3. Topics

| Topic | Key | Producer | Consumer |
| --- | --- | --- | --- |
| framl.payments.inbound.v1 | originator.account_id | payment-gateway | streaming-features |
| framl.features.updated.v1 | account_id | streaming-features | feature-store |
| framl.decisions.audit.v1 | tx_id | payment-gateway | model-governance |
| framl.cases.opened.v1 | case_id | declared; v1 opens the case by POST /v1/cases | case-investigation |
| framl.entities.resolved.v1 | entity_id | entity-resolution | pkyc-risk |
| framl.pkyc.rescore.v1 | entity_id | pkyc-risk | pkyc-risk |

Names match `specs/contracts/asyncapi.yaml` (check C6).

## 4. Jobs

Flink maintains the rolling counts and amounts in `feature_snapshot`.
Spark recomputes fan-in, fan-out, hop distance, and the structural score
exposed as `gnn_mule_embedding_score`. Both sink with JDBC to database `framl`.
Checkpoints stay on local disk.

## 5. Panel edge

api-edge fans out read models for `/v1/panel/*`. It does not own business rows.
The browser never calls ports 8081–8089 directly. Vite proxies `/v1` to 8080.

## 6. Failure

- MySQL down: `GET /health` is HTTP 503 `{"status":"DOWN"}`. `504` is the
  score SLA in section 2, not the MySQL-down response.
- Kafka down: the HTTP decision still commits if MySQL is up. One publish is
  attempted. `decision.audit_published` stays false and a 5 second scheduler
  retries. The pipeline page shows the broker as down.
- Flink down: score uses the request features or the last snapshot. It does
  not call Flink. Flink's UI port is 8091, not 8081.

## 7. Security boundary

No authentication filter. Lab lists are world-writable on purpose so management
can demo a hold. Do not treat that as a production control.
