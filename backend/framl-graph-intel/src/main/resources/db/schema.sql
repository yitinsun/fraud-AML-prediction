CREATE TABLE IF NOT EXISTS graph_node (
    node_id VARCHAR(64) NOT NULL PRIMARY KEY,
    node_type VARCHAR(32) NOT NULL,
    sar_flag BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS graph_edge (
    edge_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    from_id VARCHAR(64) NOT NULL,
    to_id VARCHAR(64) NOT NULL,
    edge_type VARCHAR(32) NOT NULL,
    observed_utc DATETIME(3) NOT NULL,
    INDEX idx_edge_from (from_id, edge_type),
    INDEX idx_edge_to (to_id, edge_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
