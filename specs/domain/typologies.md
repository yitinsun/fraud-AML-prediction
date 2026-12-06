# Typologies covered in v1

Source: `.assets/fraud-AML-prediction-0.md` section 2, narrowed to signals
the MySQL feature row can actually carry.

| Typology | v1 signal | Action source |
| --- | --- | --- |
| APP scam with live coaching | `active_call_new_payee` | bindings section 8 |
| Mule pass-through | `in_to_out_ratio_1h` >= 0.90 | bindings section 8 |
| Fan-in collection account | `bene_fan_in_unique_24h` >= 8 | bindings section 8 |
| Shared-device ring | `device_shared_cust_7d` >= 3 | bindings section 8 |
| New-device high amount | `new_device_and_high_amt` | bindings section 8 |
| Early bust-out | `account_age_days` < 30 and `amount_zscore_90d` >= 3 | bindings section 8 |
| Sanctions, corridor, or freeze | rules in bindings section 6 | BLOCK |
| Synthetic onboarding | `POST /v1/onboarding/assess` | bindings section 10 |

Not executed in v1, though named in the source notes: deepfake liveness,
consortium mule queries, mixer clustering against a live chain, and
LLM adverse-media disambiguation. Those remain documentation, not APIs.
