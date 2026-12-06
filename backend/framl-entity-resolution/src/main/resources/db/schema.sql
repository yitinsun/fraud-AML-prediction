CREATE TABLE IF NOT EXISTS entity (
    entity_id VARCHAR(64) NOT NULL PRIMARY KEY,
    entity_type VARCHAR(16) NOT NULL,
    kyc_risk_tier VARCHAR(32) NOT NULL,
    display_name VARCHAR(256) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS account (
    account_id VARCHAR(64) NOT NULL PRIMARY KEY,
    entity_id VARCHAR(64) NOT NULL,
    opened_utc DATETIME(3) NOT NULL,
    rail_status VARCHAR(32) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS device (
    device_id VARCHAR(64) NOT NULL PRIMARY KEY,
    first_seen_utc DATETIME(3) NOT NULL,
    hosting_flag BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS ubo_link (
    parent_entity_id VARCHAR(64) NOT NULL,
    child_entity_id VARCHAR(64) NOT NULL,
    depth INT NOT NULL,
    PRIMARY KEY (parent_entity_id, child_entity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS session_signal (
    session_id VARCHAR(64) NOT NULL PRIMARY KEY,
    device_id VARCHAR(64) NOT NULL,
    account_id VARCHAR(64) NOT NULL,
    active_voice_call BOOLEAN NOT NULL,
    observed_utc DATETIME(3) NOT NULL,
    ip_address VARCHAR(64) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS sanctions_entry (
    entry_id VARCHAR(64) NOT NULL PRIMARY KEY,
    name_norm VARCHAR(256) NOT NULL,
    list_name VARCHAR(64) NOT NULL,
    score_hint DOUBLE NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
