package com.yitinsun.framl.featurestore;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SpringBootApplication
class FramlFeatureStoreApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlFeatureStoreApplication.class, args);
    }
}

@RestController
class FeatureApi {
    static final String[] COLUMNS = {
            "out_tx_count_1h", "out_amount_sum_24h", "in_to_out_ratio_1h", "time_since_last_in_sec",
            "amount_zscore_90d", "is_first_time_beneficiary", "new_device_and_high_amt", "active_call_new_payee",
            "ip_proxy_or_hosting_flag", "device_shared_cust_7d", "bene_fan_in_unique_24h", "min_hops_to_sar_entity",
            "gnn_mule_embedding_score", "account_age_days", "sanctions_pep_max_score"
    };
    private final JdbcTemplate jdbc;

    FeatureApi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/health")
    ResponseEntity<Map<String, String>> health() {
        return FeatureSupport.health(() -> jdbc.queryForObject("SELECT 1", Integer.class));
    }

    @PutMapping("/v1/features/{accountId}/snapshot")
    Map<String, Object> put(@PathVariable String accountId, @RequestBody JsonNode body) {
        String id = body.path("feature_snapshot_id").asText("");
        if (id.isBlank()) {
            id = "fs_" + accountId + "_" + Instant.now().toEpochMilli();
        }
        jdbc.update("DELETE FROM feature_snapshot WHERE account_id = ? AND feature_snapshot_id = ?", accountId, id);
        jdbc.update("""
                INSERT INTO feature_snapshot (feature_snapshot_id, account_id, as_of_utc, out_tx_count_1h,
                out_amount_sum_24h, in_to_out_ratio_1h, time_since_last_in_sec, amount_zscore_90d,
                is_first_time_beneficiary, new_device_and_high_amt, active_call_new_payee, ip_proxy_or_hosting_flag,
                device_shared_cust_7d, bene_fan_in_unique_24h, min_hops_to_sar_entity, gnn_mule_embedding_score,
                account_age_days, sanctions_pep_max_score) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, id, accountId, Timestamp.from(Instant.now()),
                body.path("out_tx_count_1h").asInt(), body.path("out_amount_sum_24h").asDouble(),
                body.path("in_to_out_ratio_1h").asDouble(), body.path("time_since_last_in_sec").asLong(),
                body.path("amount_zscore_90d").asDouble(), body.path("is_first_time_beneficiary").asBoolean(),
                body.path("new_device_and_high_amt").asBoolean(), body.path("active_call_new_payee").asBoolean(),
                body.path("ip_proxy_or_hosting_flag").asBoolean(), body.path("device_shared_cust_7d").asInt(),
                body.path("bene_fan_in_unique_24h").asInt(), body.path("min_hops_to_sar_entity").asInt(),
                body.path("gnn_mule_embedding_score").asDouble(), body.path("account_age_days").asInt(),
                body.path("sanctions_pep_max_score").asDouble());
        return get(accountId);
    }

    @GetMapping("/v1/features/{accountId}/snapshot")
    Map<String, Object> get(@PathVariable String accountId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM feature_snapshot WHERE account_id = ? ORDER BY as_of_utc DESC", accountId);
        if (rows.isEmpty()) {
            throw new FeatureException(404, "NOT_FOUND", "no snapshot");
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("account_id", accountId);
        body.put("feature_snapshot_id", text(row, "FEATURE_SNAPSHOT_ID", "feature_snapshot_id"));
        body.put("as_of_utc", String.valueOf(text(row, "AS_OF_UTC", "as_of_utc")));
        for (String column : COLUMNS) {
            body.put(column, text(row, column.toUpperCase(), column));
        }
        return body;
    }

    private static Object text(Map<String, Object> row, String upper, String lower) {
        if (row.containsKey(upper)) {
            return row.get(upper);
        }
        return row.get(lower);
    }

    @ExceptionHandler(FeatureException.class)
    ResponseEntity<Map<String, Object>> onError(FeatureException exception) {
        return exception.response();
    }
}

final class FeatureSupport {
    private FeatureSupport() {
    }

    static ResponseEntity<Map<String, String>> health(Runnable ping) {
        try {
            ping.run();
            return ResponseEntity.ok(Map.of("status", "UP"));
        } catch (RuntimeException exception) {
            return ResponseEntity.status(503).body(Map.of("status", "DOWN"));
        }
    }
}

final class FeatureException extends RuntimeException {
    private final int status;
    private final String error;

    FeatureException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }

    ResponseEntity<Map<String, Object>> response() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("error", error);
        body.put("message", getMessage());
        body.put("path", "/v1/features");
        return ResponseEntity.status(status).body(body);
    }
}
