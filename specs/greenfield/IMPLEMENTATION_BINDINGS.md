# Implementation bindings

Normative behavior for code generation. If this file and another spec disagree
about a formula, JSON field, package, or table owner, this file wins.
Paths, ports, feature names, and topic names still come from
`.assets/SDD-Structure.txt`.

Gate 2 is present: `GATE2_APPROVAL.txt` contains `[APPROVED: yitin]`.
Security in `specs/brownfield/01-security-deferred.md` stays unimplemented.

## 1. Maven and packages

- `groupId`: `com.yitinsun`
- Parent artifact: `framl-platform`, packaging `pom`, version `0.1.0`
- Parent: Spring Boot `3.3.5`, Java `21`
- Base package: `com.yitinsun.framl`
- Child artifactIds: `framl-api-edge`, `framl-payment-gateway`,
  `framl-rules-guardrail`, `framl-feature-store`, `framl-scoring`,
  `framl-graph-intel`, `framl-entity-resolution`, `framl-pkyc-risk`,
  `framl-case-investigation`, `framl-model-governance`
- Each child package suffix matches the module id with hyphens removed.
  Example: `com.yitinsun.framl.paymentgateway`
- Job classes: `com.yitinsun.framl.streaming.PaymentFeatureJob`,
  `com.yitinsun.framl.batch.GraphScoreJob`

HTTP JSON uses camelCase. Persisted JSON columns store the same camelCase
documents. The score request and response stay snake_case because
`score-request.v1.schema.json` and `score-response.v1.schema.json` already
fix those names. Do not rename them.

## 2. Table owners

One database `framl`. Each listed module ships `CREATE TABLE IF NOT EXISTS`
for its tables. `decision_audit` DDL is identical in payment-gateway and
model-governance. `feature_snapshot` DDL is identical in feature-store,
`jobs/streaming-features`, and `jobs/batch-graph`.

| Module | Tables |
| --- | --- |
| api-edge | none |
| payment-gateway | payment_event, decision, decision_audit |
| rules-guardrail | sanctions_entry, corridor_rule, freeze |
| feature-store | feature_snapshot |
| scoring | none (reads model_version) |
| graph-intel | graph_node, graph_edge |
| entity-resolution | entity, account, device, ubo_link, session_signal |
| pkyc-risk | risk_rating, rescore_queue |
| case-investigation | framl_case, disposition, sar_draft |
| model-governance | model_version, decision_audit (same DDL text) |
| streaming-features | writes feature_snapshot through JDBC |
| batch-graph | writes graph_edge and feature_snapshot score columns through JDBC |

Column lists and keys are `DATA_MODEL.md`.

## 3. Clients and Kafka

Default base URLs are `http://localhost:{port}` from the control tree.
Property names: `framl.clients.rules-guardrail-url`, `feature-store-url`,
`scoring-url`, `graph-intel-url`, `entity-resolution-url`, `pkyc-risk-url`,
`case-investigation-url`, `model-governance-url`, `payment-gateway-url`.

Kafka bootstrap: `localhost:9092`. Values are JSON strings, UTF-8, no schema
registry. Consumer groups: `framl-streaming-features`, `framl-feature-store`,
`framl-model-governance`, `framl-case-investigation`, `framl-pkyc-risk`.

`GET /health` on every Spring module returns `{"status":"UP"}` with HTTP 200
when the context is up. That is a small controller, not a security filter.

## 4. Errors

Every non-2xx body is:

```json
{"status":400,"error":"MALFORMED_JSON","message":"text","path":"/v1/framl/score"}
```

`error` values: `MALFORMED_JSON`, `NOT_FOUND`, `DUPLICATE`, `BUSINESS_RULE`,
`SCORE_SLA`. No `401` or `403`.

## 5. Feature source

On `POST /v1/framl/score`:

1. If `features` is present, those 15 values are authoritative. Upsert
   `feature_snapshot` before scoring.
2. Otherwise load the latest row for `originator.account_id`.
3. If neither exists, return `422` `BUSINESS_RULE`.

The sample in `.assets/fraud-AML-prediction-2.md` takes branch 1.

## 6. Rules

`POST /v1/rules/evaluate` body is:

```json
{"event":{},"sanctionsPepMaxScore":0.04}
```

`event` is the payment event. Normalize text with `Locale.ROOT` upper case,
delete every character that is not `A-Z`, `0-9`, or space, collapse spaces,
and trim. Store sanctions names and country codes already normalized.
First matching reason wins: name hit `SANCTIONS`, then score `>= 0.92`
`SANCTIONS`, then corridor `CORRIDOR`, then freeze `FREEZE`.

Return `BLOCK` when any of these hold:

- Normalized `beneficiary.name` equals `sanctions_entry.name_norm`.
- `sanctionsPepMaxScore` `>= 0.92`.
- `beneficiary.institution_country` matches `corridor_rule.country_code`
  and `blocked` is true.
- `originator.account_id` is in `freeze`.

Otherwise return `ALLOW`. Response:

```json
{"action":"ALLOW","reason":"NONE"}
```

`reason` is `SANCTIONS`, `CORRIDOR`, `FREEZE`, or `NONE`.
A rule `BLOCK` skips the champion and the HTTP score result is `200`.

## 7. Champion formula

Weights are fixed. They are also the seed `coefficients_json` for
`framl-ensemble-v4.2.1`. Add a term only when its condition is true.
`composite_risk_score = min(1, sum of fired weights)`.

| Code | Weight | Condition |
| --- | --- | --- |
| RC_ACTIVE_CALL_NEW_PAYEE | 0.31 | active_call_new_payee |
| RC_RAPID_PASS_THROUGH | 0.24 | in_to_out_ratio_1h >= 0.90 |
| RC_GRAPH_MULE_TOPOLOGY | 0.19 | gnn_mule_embedding_score >= 0.80 |
| RC_FIRST_TIME_BENEFICIARY | 0.08 | is_first_time_beneficiary |
| RC_BENE_FAN_IN | 0.07 | bene_fan_in_unique_24h >= 8 |
| RC_NEW_ACCOUNT | 0.06 | account_age_days < 30 |
| RC_AMOUNT_ZSCORE | 0.05 | amount_zscore_90d >= 3 |
| RC_SAR_PROXIMITY | 0.05 | min_hops_to_sar_entity between 0 and 2 |
| RC_SHARED_DEVICE | 0.04 | device_shared_cust_7d >= 3 |

`fraud_ato_app_prob` is the sum of fired weights for
`RC_ACTIVE_CALL_NEW_PAYEE`, `RC_FIRST_TIME_BENEFICIARY`, `RC_NEW_ACCOUNT`,
`RC_AMOUNT_ZSCORE`, capped at 1.
`aml_mule_layering_prob` is the sum of the other fired weights, capped at 1.
`top_reason_codes` is the fired set ordered by weight descending, then code
ascending, at most 3. `feature` is the column named in section 13.
`value` is that column's value. `shap_contribution` is the weight.
`description` equals `code`.

The numeric probabilities in the asset note are an illustration. Tests assert
the action and disposition from this formula, not those illustration numbers.

## 8. Action map

Apply only when rules did not return `BLOCK`.

| Condition | action | disposition_code |
| --- | --- | --- |
| composite >= 0.85 and any of call, pass-through, or graph terms fired | HOLD_AND_CHALLENGE | FRAML_APP_MULE_HIGH_RISK |
| composite >= 0.65 or new_device_and_high_amt | STEP_UP_AUTH | FRAML_STEP_UP |
| else | ALLOW | FRAML_ALLOW |

Rule blocks use `BLOCK` and `FRAML_SANCTIONS_BLOCK`, `FRAML_CORRIDOR_BLOCK`,
or `FRAML_ACCOUNT_FREEZE`.

`create_aml_case` and `auto_draft_sar_dossier` are true for `HOLD_AND_CHALLENGE`
and `BLOCK`. `publish_consortium_mule_signal` is true when the graph term
fired. v1 sets the flag and does not call a partner.

The asset sample (call, ratio 0.97, mule score 0.89, age 7) fires the call,
pass-through, and graph terms, so the result is `HOLD_AND_CHALLENGE` /
`FRAML_APP_MULE_HIGH_RISK`.

Shadow version `framl-transformer-v5.0.0-rc2` is copied onto
`decision.shadow_version` after the response is committed. It must not be
awaited and must not change the action.

## 9. SLA

Champion HTTP wait is 50 ms. On timeout, persist `decision` with the rules
action (`BLOCK` or `ALLOW`), disposition `FRAML_SLA_FALLBACK`, and
`fallback=true`. Respond `504`:

```json
{"status":504,"error":"SCORE_SLA","message":"SCORE_SLA","path":"/v1/framl/score","fallbackAction":"ALLOW"}
```

`fallbackAction` is the stored action. Do not add champion probabilities.

## 10. Other bodies

List decisions: `GET /v1/framl/decisions?limit=50` (default 50, max 200).

```json
{"items":[{"txId":"t","action":"ALLOW","dispositionCode":"FRAML_ALLOW","latencyMs":1.0,"modelVersion":"framl-ensemble-v4.2.1"}]}
```

`GET /v1/framl/decisions/{txId}` returns the stored score response when an
audit row exists, otherwise the list item plus empty `explainability`.

Sanction create body: `{"nameNorm":"ACME","listName":"LAB","scoreHint":1.0}`.
`201` returns the row with generated `entryId`. Duplicate `nameNorm` is `409`.

Snapshot put body is the 15 feature properties in snake_case plus
`feature_snapshot_id`. Get returns that object plus `account_id` and `as_of_utc`.

Champion body is the `features` object plus `model_routing`. Unknown champion
version is `422`.

Neighborhood: `{"nodes":[{"nodeId":"a","nodeType":"ACCOUNT"}]}`.
Hops: `{"minHopsToSarEntity":-1}`.
Rings: `{"items":[{"entityId":"e","fanIn":1,"fanOut":1,"sharedDevices":0,"minHops":-1}]}`.

Entity get: `{"entityId":"e","entityType":"INDIVIDUAL","kycRiskTier":"STANDARD","displayName":"n","accountIds":[]}`.
Resolve body: `{"entityId":"e","accountId":"a","deviceId":"d"}`. `201` when the
account row is new, `200` when it already existed.
UBOs: `{"items":[{"parentEntityId":"p","childEntityId":"c","depth":1}]}`.

Onboarding body: `{"entityId":"e","entityType":"TRUST","displayName":"n","uboMaxDepth":1}`.
Response: `{"entityId":"e","review":true,"reasons":["UBO_DEPTH"]}`.
`review` is true when `uboMaxDepth >= 4`, `entityType` is `TRUST`, or the
display name is an exact sanctions hit. Reasons: `UBO_DEPTH`, `TRUST`, `SANCTIONS`.

Session body: `{"sessionId":"s","accountId":"a","deviceId":"d","activeVoiceCallDetected":true,"ipAddress":"203.0.113.5"}`.
Response: `{"sessionId":"s","risk":"HIGH","activeCallNewPayee":false}`.
`risk` is `HIGH` when the call flag is true, else `LOW`. Persist `session_signal`.
`activeCallNewPayee` is true only when the call flag is true and that account
has no prior settled payment to the same beneficiary. This endpoint has no
beneficiary, so the flag is false here.

pKYC rating: `{"entityId":"e","tier":"STANDARD","scoredUtc":"2026-12-05T00:00:00Z"}`.
Queue: `{"items":[{"entityId":"e","reason":"NEW_ACCOUNT","queuedUtc":"2026-12-05T00:00:00Z"}]}`.
Rescore sets tier `HIGH` when `account_age_days < 30` on the latest snapshot,
else `STANDARD`, and removes the queue row.

Case create: `{"txId":"t","queueName":"PRIORITY_FRAML_INVESTIGATIONS"}`.
`201` body includes generated `caseId` and `status` `OPEN`.
Duplicate open case for the same `txId` is `409`.
Disposition body: `{"outcome":"CONFIRMED"}`.
SAR draft writes this narrative and returns it:

`Case {caseId} transaction {txId} action {action}. Snapshot {snapshotId}. Reasons: {codes}.`

Missing snapshot is `422`.

Models list: `{"items":[{"version":"framl-ensemble-v4.2.1","role":"CHAMPION","active":true}]}`.
Promote sets that version `active=true` and others `active=false`, and sets
`role` to `CHAMPION`. The previous champion becomes `SHADOW`.

Command center:

```json
{"championVersion":"framl-ensemble-v4.2.1","decisionCounts":{"ALLOW":0,"STEP_UP_AUTH":0,"HOLD_AND_CHALLENGE":0,"BLOCK":0},"openCases":0,"pkycQueueDepth":0,"recentDecisions":[]}
```

Pipeline health lists every Spring id and port plus `mysql`, `kafka`, `flink`,
and `spark` as `UP` or `DOWN`. Latency budget stages, in order, are rules 5 ms,
features 10 ms, scoring 17 ms, policy 8 ms, publish 35 ms, total 75 ms.

## 11. Jobs

Flink 1.20.1 uses processing time, parallelism 1, sliding windows with a
5 second slide. Checkpoint directory `file:///tmp/framl-flink-checkpoints`.
UI port `8091`. A new snapshot row fills every NOT NULL feature column:
booleans `false`, counts and amounts `0`, `min_hops_to_sar_entity` `-1`,
`time_since_last_in_sec` `-1`, `gnn_mule_embedding_score` `0`,
`sanctions_pep_max_score` `0`. Updates then overwrite only the columns below.

Flink, from `framl.payments.inbound.v1`, updates these columns:

- `out_tx_count_1h`: outbound events in a 1 hour window
- `out_amount_sum_24h`: outbound amount sum in 24 hours
- `in_to_out_ratio_1h`: `out_amount_sum_1h / max(in_amount_sum_1h, 1)`
- `time_since_last_in_sec`: seconds since the last inbound credit whose amount
  is at least half the current amount, or `-1` when none
- `amount_zscore_90d`: `(amount - mean_90d) / max(std_90d, 1)` using Flink
  state for mean and std. No extra MySQL column for mean or std.
- `account_age_days` from `originator.account_opened_utc` when present

Spark 3.5.3 master is `local[*]`. UI port `8092`. It writes `TRANSFERS_TO`
edges from originator account to beneficiary account and `LOGGED_IN_FROM`
edges from `session_context.device_id` to the originator account. A node is
SAR when `graph_node.sar_flag` is true. Each run sets `sar_flag` true for the
beneficiary account of a case whose latest disposition `outcome` is
`CONFIRMED`. It does not set the flag back to false.

Spark sets:

- `bene_fan_in_unique_24h` and `device_shared_cust_7d` from those edges
- `min_hops_to_sar_entity` to the shortest path to a node marked `SAR`, or `-1`
  when the path is longer than 4
- `gnn_mule_embedding_score = min(1, 0.05 * fanIn + 0.05 * sharedDevices + (hops < 0 ? 0 : 0.20 / hops))`

Other feature columns are left unchanged by that job.

## 12. Seed

Insert champion and shadow rows. Champion `coefficients_json` is exactly
`{"RC_ACTIVE_CALL_NEW_PAYEE":0.31,"RC_RAPID_PASS_THROUGH":0.24,"RC_GRAPH_MULE_TOPOLOGY":0.19,"RC_FIRST_TIME_BENEFICIARY":0.08,"RC_BENE_FAN_IN":0.07,"RC_NEW_ACCOUNT":0.06,"RC_AMOUNT_ZSCORE":0.05,"RC_SAR_PROXIMITY":0.05,"RC_SHARED_DEVICE":0.04}`.
Shadow `coefficients_json` is `{}`. No sanction, freeze, or corridor rows are
seeded. Tests insert the rows they need.

## 13. Closed decisions

Nothing in this section is optional. Do not stop to ask.

Reason code to feature:

| Code | feature |
| --- | --- |
| RC_ACTIVE_CALL_NEW_PAYEE | active_call_new_payee |
| RC_RAPID_PASS_THROUGH | in_to_out_ratio_1h |
| RC_GRAPH_MULE_TOPOLOGY | gnn_mule_embedding_score |
| RC_FIRST_TIME_BENEFICIARY | is_first_time_beneficiary |
| RC_BENE_FAN_IN | bene_fan_in_unique_24h |
| RC_NEW_ACCOUNT | account_age_days |
| RC_AMOUNT_ZSCORE | amount_zscore_90d |
| RC_SAR_PROXIMITY | min_hops_to_sar_entity |
| RC_SHARED_DEVICE | device_shared_cust_7d |

Challenge fields on a 200 score response:

| action | challenge_type | routing_queue |
| --- | --- | --- |
| ALLOW | NONE | NONE |
| STEP_UP_AUTH | STEP_UP_AUTH | FRAUD_STEP_UP |
| HOLD_AND_CHALLENGE | COOLING_OFF_WARNING_AND_OUT_OF_BAND_CALLBACK | PRIORITY_FRAML_INVESTIGATIONS |
| BLOCK | NONE | SANCTIONS_REVIEW |

`scorePayment` order:

1. Invalid JSON or a missing required score-request field: `400` `MALFORMED_JSON`.
2. `transaction.amount <= 0`: `422` `BUSINESS_RULE`.
3. Existing `tx_id`: `409` `DUPLICATE`. Do not call rules or scoring.
4. Resolve features (section 5). Missing `feature_snapshot_id` becomes `fs_{accountId}_{epochMillis}`.
5. Insert `payment_event`. Publish `framl.payments.inbound.v1` once. On exception, continue.
6. Call rules with the event and `sanctions_pep_max_score`.
7. On `BLOCK`, skip the champion. On rules connection failure, take the SLA path with `fallbackAction` `ALLOW`.
8. Otherwise call the champion and wait 50 ms.
9. Insert `decision` and upsert `decision_audit` on `tx_id`.
10. Publish `framl.decisions.audit.v1` once. Success sets `audit_published` true. Failure leaves it false.
11. When `create_aml_case` is true, `POST /v1/cases` with a 20 ms wait. On failure, still return the score.
12. When that post returns `201` and `auto_draft_sar_dossier` is true, `POST` the SAR draft with a 20 ms wait. On failure, still return the score.
13. `latency_ms` is the payment-gateway elapsed time in milliseconds, one decimal.

A scheduler in payment-gateway every 5000 ms republishes rows with
`audit_published` false and then sets the flag true on success.

Ids: sanction `entryId` is `ent_` plus a UUID with hyphens removed. `caseId`
is `case_` plus a UUID with hyphens removed. Clock is UTC.

Disposition `outcome` is only `CONFIRMED`, `FALSE_POSITIVE`, or `ESCALATED`.
Case `status` stays `OPEN`. There is no close API.

`POST /v1/entities/resolve` for a new account also publishes
`framl.entities.resolved.v1`. pkyc-risk inserts `rescore_queue` reason
`NEW_ACCOUNT`. Rescore with no snapshot stores tier `STANDARD`.
`GET` rating with no row is `404`.

`limit` below 1 or above 200 is `422` `BUSINESS_RULE`. Unknown JSON properties
are ignored. `GET /health` pings MySQL with `SELECT 1` and a 1 second timeout.
Failure is HTTP 503 `{"status":"DOWN"}`. That body is not the error envelope.

api-edge implements the three `/v1/panel/*` routes and forwards every other
`/v1` path to the owning port, unchanged. Forward timeout is 2000 ms, except
`POST /v1/framl/score`, which waits 100 ms. Connection failure on score is
`504` `SCORE_SLA` with `fallbackAction` `ALLOW`. Connection failure on any
other forward is `422` `BUSINESS_RULE` message `UPSTREAM_DOWN`.

`recentDecisions` is the newest 10 list-item objects.
Pipeline health is HTTP 200:

```json
{"mysql":"UP","kafka":"DOWN","flink":"DOWN","spark":"DOWN","services":[{"id":"api-edge","port":8080,"status":"UP"}]}
```

`services` lists all ten Spring ids in control-tree order. Probe MySQL with
`SELECT 1`. Probe Kafka `localhost:9092`, Flink `localhost:8091`, Spark
`localhost:8092`, and each service port with a 300 ms TCP connect.
Latency budget is HTTP 200:

```json
{"totalMs":75,"stages":[{"name":"rules","budgetMs":5},{"name":"features","budgetMs":10},{"name":"scoring","budgetMs":17},{"name":"policy","budgetMs":8},{"name":"publish","budgetMs":35}]}
```

The lists page creates sanctions and only displays corridors. There is no
corridor create API. Interdictions hide `ALLOW` and show the other three actions.

`docker-compose.yml` at the repo root has one service, `kafka`. Do not add
a MySQL service. Host `mysqld` 8.0.27 already listens on port 3306, and
database `framl` already exists there (`utf8mb4` / `utf8mb4_unicode_ci`).
`kafka` uses image `apache/kafka:3.8.0`, host port `9092:9092`, and these
environment values: `KAFKA_NODE_ID=1`,
`KAFKA_PROCESS_ROLES=broker,controller`,
`KAFKA_LISTENERS=PLAINTEXT://0.0.0.0:9092,CONTROLLER://0.0.0.0:9093`,
`KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://localhost:9092`,
`KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER`,
`KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT`,
`KAFKA_CONTROLLER_QUORUM_VOTERS=1@kafka:9093`,
`KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1`,
`KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=1`,
`KAFKA_TRANSACTION_STATE_LOG_MIN_ISR=1`,
`CLUSTER_ID=MkU3OEVBNTcwNTJENDM2Qk`.
Spring modules and jobs are host processes. Each module Dockerfile is
`FROM eclipse-temurin:21-jre`, copy `target/*.jar` to `/app.jar`, entrypoint
`java -jar /app.jar`. Job Maven coordinates: `flink-streaming-java` 1.20.1,
`flink-clients` 1.20.1, `flink-connector-kafka` 3.3.0-1.20,
`spark-sql_2.13` 3.5.3, and `mysql-connector-j` 8.4.0.

Asset-note items that are not endpoints stay unbuilt: deepfake checks,
consortium calls, chain analytics, and LLM SAR text. Do not stop on them.
