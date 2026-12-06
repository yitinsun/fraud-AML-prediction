# MySQL 8 data model

One database: `framl`. Character set `utf8mb4`. Engine `InnoDB`.
No other database. Hibernate does not create tables.

Feature columns below are check C4. Names and types match
`.assets/fraud-AML-prediction-2.md` section 2 and
`specs/contracts/score-request.v1.schema.json`.

## feature_snapshot

Primary key: `account_id` plus `feature_snapshot_id`.

| Column | SQL type |
| --- | --- |
| feature_snapshot_id | varchar(64) |
| account_id | varchar(64) |
| as_of_utc | datetime(3) |
| out_tx_count_1h | int |
| out_amount_sum_24h | double |
| in_to_out_ratio_1h | float |
| time_since_last_in_sec | bigint |
| amount_zscore_90d | float |
| is_first_time_beneficiary | boolean |
| new_device_and_high_amt | boolean |
| active_call_new_payee | boolean |
| ip_proxy_or_hosting_flag | boolean |
| device_shared_cust_7d | int |
| bene_fan_in_unique_24h | int |
| min_hops_to_sar_entity | tinyint |
| gnn_mule_embedding_score | float |
| account_age_days | int |
| sanctions_pep_max_score | float |

`min_hops_to_sar_entity` uses `-1` when the path is longer than 4.

## Other tables

Types below are the DDL. Strings are `varchar` of the shown length.
Timestamps are `datetime(3)`. JSON columns are MySQL `json`.
Booleans are `boolean`. Every listed column is `NOT NULL` unless marked null.
Owners are `IMPLEMENTATION_BINDINGS.md` section 2.

- `entity`: `entity_id` varchar(64) PK, `entity_type` varchar(16), `kyc_risk_tier` varchar(32), `display_name` varchar(256)
- `account`: `account_id` varchar(64) PK, `entity_id` varchar(64), `opened_utc`, `rail_status` varchar(32)
- `device`: `device_id` varchar(64) PK, `first_seen_utc`, `hosting_flag` boolean default false
- `ubo_link`: PK (`parent_entity_id`, `child_entity_id`) both varchar(64), `depth` int
- `session_signal`: `session_id` varchar(64) PK, `device_id` varchar(64), `account_id` varchar(64), `active_voice_call` boolean, `observed_utc`, `ip_address` varchar(64) null
- `payment_event`: `tx_id` varchar(64) PK, `payload_json` json, `received_utc`
- `decision`: `tx_id` varchar(64) PK, `action` varchar(32), `disposition_code` varchar(64), `latency_ms` double, `model_version` varchar(64), `shadow_version` varchar(64) null, `fallback` boolean default false, `audit_published` boolean default false
- `graph_node`: `node_id` varchar(64) PK, `node_type` varchar(32), `sar_flag` boolean default false
- `graph_edge`: `edge_id` bigint PK auto_increment, `from_id` varchar(64), `to_id` varchar(64), `edge_type` varchar(32), `observed_utc`
- `sanctions_entry`: `entry_id` varchar(64) PK, `name_norm` varchar(256), `list_name` varchar(64), `score_hint` double
- `corridor_rule`: `corridor_id` varchar(64) PK, `country_code` char(2), `blocked` boolean
- `freeze`: `account_id` varchar(64) PK, `reason` varchar(256)
- `framl_case`: `case_id` varchar(64) PK, `tx_id` varchar(64), `status` varchar(32), `queue_name` varchar(64)
- `disposition`: `disposition_id` bigint PK auto_increment, `case_id` varchar(64), `outcome` varchar(64), `noted_utc`
- `sar_draft`: `case_id` varchar(64) PK, `narrative` text, `cited_feature_snapshot_id` varchar(64)
- `model_version`: `version` varchar(64) PK, `role` varchar(16), `coefficients_json` json, `active` boolean
- `decision_audit`: `tx_id` varchar(64) PK, `feature_snapshot_id` varchar(64), `reason_json` json, `written_utc`
- `risk_rating`: `entity_id` varchar(64) PK, `tier` varchar(32), `scored_utc`
- `rescore_queue`: `entity_id` varchar(64) PK, `reason` varchar(256), `queued_utc`

`decision.action` is one of `ALLOW`, `STEP_UP_AUTH`, `HOLD_AND_CHALLENGE`, `BLOCK`.
All 15 feature columns on `feature_snapshot` are `NOT NULL`.

Seed two model rows: `framl-ensemble-v4.2.1` role `CHAMPION` and
`framl-transformer-v5.0.0-rc2` role `SHADOW`.

## Indexes

- `payment_event.tx_id` unique
- `decision.tx_id` unique
- `feature_snapshot (account_id, as_of_utc)`
- `graph_edge (from_id, edge_type)` and `(to_id, edge_type)`
- `sanctions_entry.name_norm`
