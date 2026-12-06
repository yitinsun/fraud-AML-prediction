CREATE TABLE IF NOT EXISTS framl_case (
    case_id VARCHAR(64) NOT NULL PRIMARY KEY,
    tx_id VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    queue_name VARCHAR(64) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS disposition (
    disposition_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    case_id VARCHAR(64) NOT NULL,
    outcome VARCHAR(64) NOT NULL,
    noted_utc DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS sar_draft (
    case_id VARCHAR(64) NOT NULL PRIMARY KEY,
    narrative TEXT NOT NULL,
    cited_feature_snapshot_id VARCHAR(64) NOT NULL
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
