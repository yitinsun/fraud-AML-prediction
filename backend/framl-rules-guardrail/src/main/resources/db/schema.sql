CREATE TABLE IF NOT EXISTS sanctions_entry (
    entry_id VARCHAR(64) NOT NULL PRIMARY KEY,
    name_norm VARCHAR(256) NOT NULL,
    list_name VARCHAR(64) NOT NULL,
    score_hint DOUBLE NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS corridor_rule (
    corridor_id VARCHAR(64) NOT NULL PRIMARY KEY,
    country_code CHAR(2) NOT NULL,
    blocked BOOLEAN NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS freeze (
    account_id VARCHAR(64) NOT NULL PRIMARY KEY,
    reason VARCHAR(256) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
