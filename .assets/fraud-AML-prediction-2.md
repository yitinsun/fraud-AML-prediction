# Instant Payment Real-Time FRAML Pipeline

Here is a production-grade specification for an instant payment (e.g., FedNow, RTP, SEPA Instant) real-time FRAML pipeline, designed for **sub-75ms end-to-end decisioning** with point-in-time feature correctness and regulatory auditability.

---

## 1. Streaming Payment Event Contract (`framl.payments.inbound.v1`)

Ingested from the payment switch immediately upon ISO 20022 (`pacs.008`) validation, prior to settlement finality. Partitioned by `originator.account_id`.

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "event_id": "evt_01JED9X8K2M4N7P9Q1R3S5T7V9",
  "event_timestamp_utc": "2026-12-05T22:51:12.418Z",
  "rail": "FEDNOW",
  "message_type": "pacs.008.001.08",
  "transaction": {
    "tx_id": "20261205021000021B1Q234567890",
    "end_to_end_id": "E2E-998172635",
    "amount": 4850.00,
    "currency": "USD",
    "direction": "OUTBOUND",
    "purpose_code": "SALA"
  },
  "originator": {
    "customer_id": "cust_8841209",
    "account_id": "acct_44109283",
    "account_opened_utc": "2026-11-28T14:20:00Z",
    "kyc_tier": "STANDARD",
    "entity_type": "INDIVIDUAL"
  },
  "beneficiary": {
    "name": "Apex Digital Assets LLC",
    "account_id": "ext_99018273645",
    "routing_bic": "021000021",
    "institution_country": "US",
    "is_internal_on_us": false
  },
  "session_context": {
    "session_id": "sess_77a8b9c0d1",
    "device_id": "dev_fp_33910a8b",
    "ip_address": "198.51.100.42",
    "auth_method": "PASSKEY_BIOMETRIC",
    "active_voice_call_detected": true,
    "session_duration_sec": 38,
    "biometric_cadence_score": 0.21
  }
}

```

---

## 2. Point-in-Time Online Feature Store Schema

Served from a low-latency key-value store (e.g., Redis/Aerospike/DynamoDB) updated continuously by Apache Flink sliding-window jobs and asynchronous graph workers.

| Feature Group | Feature Name | Data Type | Computation / Window | FRAML Signal Captured |
| --- | --- | --- | --- | --- |
| **Velocity & Pass-Through** | `out_tx_count_1h` | `int32` | Rolling 1h count of outbound instant/P2P transfers | Rapid account draining / burst layering |
| | `out_amount_sum_24h` | `float64` | Rolling 24h sum of outbound USD volume | Structuring / daily limit probing |
| | `in_to_out_ratio_1h` | `float32` | `out_amount_sum_1h / max(in_amount_sum_1h, 1.0)` | Mule funnel behavior (funds in $\to$ immediately out) |
| | `time_since_last_in_sec` | `int64` | Seconds elapsed since last inbound credit $\ge$ 50% of current `amount` | Automated pass-through / mule forwarding |
| **Behavioral Baseline** | `amount_zscore_90d` | `float32` | `(tx.amount - mean_90d) / max(std_90d, 1.0)` | Deviation from customer's normal spend profile |
| | `is_first_time_beneficiary` | `bool` | `true` if `(originator, beneficiary)` has 0 settled tx in 365d | Authorized Push Payment (APP) scam / ATO payout |
| | `new_device_and_high_amt` | `bool` | `device_age_hours < 24 AND tx.amount > 1000` | Credential stuffing / Account Takeover (ATO) |
| **Session & Scam** | `active_call_new_payee` | `bool` | `active_voice_call_detected AND is_first_time_beneficiary` | Victim being coached live by an impersonation scammer |
| | `ip_proxy_or_hosting_flag` | `bool` | ASN lookup against residential proxy/datacenter feeds | Anonymized attacker infrastructure |
| **Graph & Consortium** | `device_shared_cust_7d` | `int32` | Distinct `customer_id` count on `device_id` in 7d | Mule ring controller operating multiple accounts |
| | `bene_fan_in_unique_24h` | `int32` | Distinct senders to `beneficiary.account_id` in 24h | Collection/funnel mule account |
| | `min_hops_to_sar_entity` | `int8` | Shortest path in entity graph to confirmed SAR/fraud node (`-1` if $>4$) | Direct or 2nd-degree network contagion |
| | `gnn_mule_embedding_score` | `float32` | Precomputed inductive GraphSAGE/GAT risk probability | Structural layering / collusive ring topology |
| **pKYC & Compliance** | `account_age_days` | `int32` | Days since `account_opened_utc` | Early-stage synthetic identity bust-out |
| | `sanctions_pep_max_score` | `float32` | Highest fuzzy/vector match score across screening lists | Regulatory sanctions/PEP exposure |

---

## 3. Real-Time Scoring Service Contract (`POST /v1/framl/score`)

Synchronous gRPC/HTTP2 interface called by the Payment Risk Gateway. Enforces a strict **50ms SLA timeout** (falling back to deterministic rule guardrails if exceeded).

### Request Payload

```json
{
  "request_id": "req_9988776655",
  "event": { "...": "Full framl.payments.inbound.v1 payload" },
  "features": {
    "out_tx_count_1h": 3,
    "out_amount_sum_24h": 9200.00,
    "in_to_out_ratio_1h": 0.97,
    "time_since_last_in_sec": 142,
    "amount_zscore_90d": 4.82,
    "is_first_time_beneficiary": true,
    "new_device_and_high_amt": false,
    "active_call_new_payee": true,
    "ip_proxy_or_hosting_flag": false,
    "device_shared_cust_7d": 4,
    "bene_fan_in_unique_24h": 11,
    "min_hops_to_sar_entity": 2,
    "gnn_mule_embedding_score": 0.89,
    "account_age_days": 7,
    "sanctions_pep_max_score": 0.04
  },
  "model_routing": {
    "champion_model_version": "framl-ensemble-v4.2.1",
    "shadow_model_version": "framl-transformer-v5.0.0-rc2"
  }
}

```

### Response Payload

Designed to drive immediate payment orchestration **and** emit immutable MRM/SAR audit records.

```json
{
  "request_id": "req_9988776655",
  "tx_id": "20261205021000021B1Q234567890",
  "latency_ms": 18.4,
  "decision": {
    "action": "HOLD_AND_CHALLENGE",
    "disposition_code": "FRAML_APP_MULE_HIGH_RISK",
    "challenge_type": "COOLING_OFF_WARNING_AND_OUT_OF_BAND_CALLBACK",
    "routing_queue": "PRIORITY_FRAML_INVESTIGATIONS"
  },
  "scores": {
    "composite_risk_score": 0.934,
    "fraud_ato_app_prob": 0.912,
    "aml_mule_layering_prob": 0.885,
    "sanctions_rule_triggered": false
  },
  "explainability": {
    "model_version": "framl-ensemble-v4.2.1",
    "feature_snapshot_id": "fstore_snap_01JED9X8M9",
    "top_reason_codes": [
      {
        "code": "RC_ACTIVE_CALL_NEW_PAYEE",
        "feature": "active_call_new_payee",
        "value": true,
        "shap_contribution": 0.31,
        "description": "High-value payment to first-time beneficiary initiated during an active voice call"
      },
      {
        "code": "RC_RAPID_PASS_THROUGH",
        "feature": "in_to_out_ratio_1h",
        "value": 0.97,
        "shap_contribution": 0.24,
        "description": "97% of funds received within the past hour are being immediately transferred out"
      },
      {
        "code": "RC_GRAPH_MULE_TOPOLOGY",
        "feature": "gnn_mule_embedding_score",
        "value": 0.89,
        "shap_contribution": 0.19,
        "description": "Beneficiary exhibits high fan-in (11 senders/24h) and 2-hop proximity to confirmed SAR cluster"
      }
    ]
  },
  "downstream_triggers": {
    "create_aml_case": true,
    "auto_draft_sar_dossier": true,
    "publish_consortium_mule_signal": true
  }
}

```

---

## 4. End-to-End Execution Pipeline (Sub-75ms Budget)

1. **0–5 ms | Schema & Deterministic Guardrails:** Validate ISO 20022 payload; evaluate hard statutory blocks (OFAC/EU sanctions exact hits, blocked corridors, account freezes). Immediate `BLOCK` if matched.
2. **5–15 ms | Parallel Feature Hydration:** Single batched multi-key lookup fetches Flink real-time velocity windows, customer baseline stats, and precomputed GNN node embeddings (`feature_snapshot_id` recorded for point-in-time auditability).
3. **15–32 ms | Champion + Shadow Inference:** Execute Champion GBDT/sequence ensemble synchronously to produce `fraud_ato_app_prob`, `aml_mule_layering_prob`, and TreeSHAP reason codes. Fire Challenger/Shadow model asynchronously without blocking the hot path.
4. **32–40 ms | Policy Matrix & Action Mapping:** Combine ML probabilities with regulatory thresholds (`ALLOW`, `STEP_UP_AUTH`, `HOLD_AND_CHALLENGE` for APP scam cooling-off intervention, or `BLOCK`).
5. **40–75 ms | Payment Release & Async Audit Fan-Out:** Return `decision.action` to the payment rail switch while publishing the full input feature vector, SHAP explanations, and model version to an immutable Apache Iceberg audit log and the Agentic SAR Investigation queue.
