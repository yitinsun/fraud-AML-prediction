CREATE TABLE IF NOT EXISTS payment_event (
    tx_id VARCHAR(64) NOT NULL PRIMARY KEY,
    payload_json JSON NOT NULL,
    received_utc DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS decision (
    tx_id VARCHAR(64) NOT NULL PRIMARY KEY,
    action VARCHAR(32) NOT NULL,
    disposition_code VARCHAR(64) NOT NULL,
    latency_ms DOUBLE NOT NULL,
    model_version VARCHAR(64) NOT NULL,
    shadow_version VARCHAR(64) NULL,
    fallback BOOLEAN NOT NULL DEFAULT FALSE,
    audit_published BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS decision_audit (
    tx_id VARCHAR(64) NOT NULL PRIMARY KEY,
    feature_snapshot_id VARCHAR(64) NOT NULL,
    reason_json JSON NOT NULL,
    written_utc DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
