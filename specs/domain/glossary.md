# Glossary

Terms used by the specs. Industry definitions in `.assets/fraud-AML-prediction-0.md`
still apply. Where this file names a v1 mechanism, the specs win.

| Term | Meaning in v1 |
| --- | --- |
| FRAML | One platform for fraud and AML. Not two case systems. |
| Hot path | `POST /v1/framl/score` inside the 75 ms budget. |
| Champion | `framl-ensemble-v4.2.1`, pure Java coefficients in MySQL. |
| Shadow | `framl-transformer-v5.0.0-rc2`, recorded, not blocking. |
| Action | `ALLOW`, `STEP_UP_AUTH`, `HOLD_AND_CHALLENGE`, or `BLOCK`. |
| Feature snapshot | One `feature_snapshot` row, point-in-time for a decision. |
| Structural score | Value stored in `gnn_mule_embedding_score` by Spark. |
| pKYC | Event-driven rescore queue, not a 1/3/5 year batch cycle. |
| SAR draft | Template narrative in `sar_draft`. Not an external LLM. |
| Lab list | Sanctions or corridor rows an operator can insert with no login. |
| api-edge | The only HTTP origin the panel uses. |
| Security version | Future work in `specs/brownfield/01-security-deferred.md`. |

Rail values allowed on the payment event: `FEDNOW`, `RTP`, `SEPA_INSTANT`,
`ACH`, `WIRE`, `CARD`, `CRYPTO`.
Entity types: `INDIVIDUAL`, `CORPORATE`, `TRUST`.
