CREATE TABLE IF NOT EXISTS model_version (
    version VARCHAR(64) NOT NULL PRIMARY KEY,
    role VARCHAR(16) NOT NULL,
    coefficients_json JSON NOT NULL,
    active BOOLEAN NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT IGNORE INTO model_version (version, role, coefficients_json, active) VALUES
('framl-ensemble-v4.2.1', 'CHAMPION', '{"RC_ACTIVE_CALL_NEW_PAYEE":0.31,"RC_RAPID_PASS_THROUGH":0.24,"RC_GRAPH_MULE_TOPOLOGY":0.19,"RC_FIRST_TIME_BENEFICIARY":0.08,"RC_BENE_FAN_IN":0.07,"RC_NEW_ACCOUNT":0.06,"RC_AMOUNT_ZSCORE":0.05,"RC_SAR_PROXIMITY":0.05,"RC_SHARED_DEVICE":0.04}', TRUE),
('framl-transformer-v5.0.0-rc2', 'SHADOW', '{}', FALSE);
CREATE TABLE IF NOT EXISTS decision_audit (
    tx_id VARCHAR(64) NOT NULL PRIMARY KEY,
    feature_snapshot_id VARCHAR(64) NOT NULL,
    reason_json JSON NOT NULL,
    written_utc DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
