package com.yitinsun.framl.pkycrisk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SpringBootApplication
class FramlPkycRiskApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlPkycRiskApplication.class, args);
    }
}

@RestController
class PkycApi {
    private final JdbcTemplate jdbc;

    PkycApi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/health")
    ResponseEntity<Map<String, String>> health() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("status", "UP"));
        } catch (RuntimeException exception) {
            return ResponseEntity.status(503).body(Map.of("status", "DOWN"));
        }
    }

    @GetMapping("/v1/pkyc/{entityId}/rating")
    Map<String, Object> rating(@PathVariable String entityId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT entity_id, tier, scored_utc FROM risk_rating WHERE entity_id = ?", entityId);
        if (rows.isEmpty()) {
            throw new PkycException(404, "NOT_FOUND", "no rating");
        }
        return rows.get(0);
    }

    @GetMapping("/v1/pkyc/queue")
    Map<String, Object> queue() {
        return Map.of("items", jdbc.queryForList("SELECT entity_id, reason, queued_utc FROM rescore_queue"));
    }

    @PostMapping("/v1/pkyc/{entityId}/rescore")
    Map<String, Object> rescore(@PathVariable String entityId) {
        List<Map<String, Object>> snaps = jdbc.queryForList(
                "SELECT account_age_days FROM feature_snapshot WHERE account_id = ? ORDER BY as_of_utc DESC", entityId);
        String tier = "STANDARD";
        if (!snaps.isEmpty()) {
            int age = Integer.parseInt(String.valueOf(snaps.get(0).getOrDefault("ACCOUNT_AGE_DAYS", snaps.get(0).get("account_age_days"))));
            if (age < 30) {
                tier = "HIGH";
            }
        }
        jdbc.update("DELETE FROM risk_rating WHERE entity_id = ?", entityId);
        jdbc.update("INSERT INTO risk_rating (entity_id, tier, scored_utc) VALUES (?,?,?)", entityId, tier, Timestamp.from(Instant.now()));
        jdbc.update("DELETE FROM rescore_queue WHERE entity_id = ?", entityId);
        return Map.of("entityId", entityId, "tier", tier);
    }

    @ExceptionHandler(PkycException.class)
    ResponseEntity<Map<String, Object>> onError(PkycException exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", exception.status);
        body.put("error", exception.error);
        body.put("message", exception.getMessage());
        body.put("path", "/v1/pkyc");
        return ResponseEntity.status(exception.status).body(body);
    }
}

final class PkycException extends RuntimeException {
    final int status;
    final String error;

    PkycException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }
}
