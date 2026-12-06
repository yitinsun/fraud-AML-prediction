# Service catalog

Ids, ports, and operationIds are fixed by `.assets/SDD-Structure.txt` sections 7
and 9 and by `PRD.md` section 6. Do not add a service without editing those
three together.

| Module | Port | Process | Kafka role |
| --- | --- | --- | --- |
| api-edge | 8080 | Spring Boot | none |
| payment-gateway | 8081 | Spring Boot | produces payments and decisions; opens cases by HTTP |
| rules-guardrail | 8082 | Spring Boot | none |
| feature-store | 8083 | Spring Boot | consumes feature updates |
| scoring | 8084 | Spring Boot | none |
| graph-intel | 8085 | Spring Boot | none |
| entity-resolution | 8086 | Spring Boot | produces entity links |
| pkyc-risk | 8087 | Spring Boot | produces and consumes rescore |
| case-investigation | 8088 | Spring Boot | case HTTP API; cases topic is declared |
| model-governance | 8089 | Spring Boot | consumes decision audit |
| streaming-features | none | Flink 1.20.1 | consumes payments, produces features |
| batch-graph | none | Spark 3.5.3 | none (JDBC to MySQL) |

## Ownership

Each operationId in `PRD.md` section 6 has one owner. api-edge may proxy a
path for the panel, but the owner remains the module in that table.
`GET /health` is implemented by every Spring module and is not proxied as a
business API.

## Champion path

`scorePayment` calls `evaluateRules` first. A rule `BLOCK` skips scoring.
Otherwise it uses request features when present, else `getSnapshot`, then
`scoreChampion`. Weights and the action map are `IMPLEMENTATION_BINDINGS.md`.
It writes the decision, publishes `framl.decisions.audit.v1`, and opens a case
only when `create_aml_case` is true.

## Lab limits

No service mesh, no discovery server, and no gateway authentication.
Base URLs are `http://localhost:{port}`.
