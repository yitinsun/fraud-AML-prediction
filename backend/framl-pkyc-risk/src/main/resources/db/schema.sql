CREATE TABLE IF NOT EXISTS risk_rating (
    entity_id VARCHAR(64) NOT NULL PRIMARY KEY,
    tier VARCHAR(32) NOT NULL,
    scored_utc DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS rescore_queue (
    entity_id VARCHAR(64) NOT NULL PRIMARY KEY,
    reason VARCHAR(256) NOT NULL,
    queued_utc DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS feature_snapshot (
    feature_snapshot_id VARCHAR(64) NOT NULL,
    account_id VARCHAR(64) NOT NULL,
    as_of_utc DATETIME(3) NOT NULL,
    out_tx_count_1h INT NOT NULL,
    out_amount_sum_24h DOUBLE NOT NULL,
    in_to_out_ratio_1h FLOAT NOT NULL,
    time_since_last_in_sec BIGINT NOT NULL,
    amount_zscore_90d FLOAT NOT NULL,
    is_first_time_beneficiary BOOLEAN NOT NULL,
    new_device_and_high_amt BOOLEAN NOT NULL,
    active_call_new_payee BOOLEAN NOT NULL,
    ip_proxy_or_hosting_flag BOOLEAN NOT NULL,
    device_shared_cust_7d INT NOT NULL,
    bene_fan_in_unique_24h INT NOT NULL,
    min_hops_to_sar_entity TINYINT NOT NULL,
    gnn_mule_embedding_score FLOAT NOT NULL,
    account_age_days INT NOT NULL,
    sanctions_pep_max_score FLOAT NOT NULL,
    PRIMARY KEY (account_id, feature_snapshot_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
