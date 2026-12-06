package com.yitinsun.framl.entityresolution;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringBootApplication
class FramlEntityResolutionApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlEntityResolutionApplication.class, args);
    }
}

@RestController
class EntityApi {
    private final JdbcTemplate jdbc;

    EntityApi(JdbcTemplate jdbc) {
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

    @GetMapping("/v1/entities/{entityId}")
    Map<String, Object> get(@PathVariable String entityId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM entity WHERE entity_id = ?", entityId);
        if (rows.isEmpty()) {
            throw new EntityException(404, "NOT_FOUND", "unknown entity");
        }
        List<Map<String, Object>> accounts = jdbc.queryForList("SELECT account_id FROM account WHERE entity_id = ?", entityId);
        Map<String, Object> body = new LinkedHashMap<>(rows.get(0));
        body.put("accountIds", accounts);
        return body;
    }

    @PostMapping("/v1/entities/resolve")
    ResponseEntity<Map<String, Object>> resolve(@RequestBody JsonNode body) {
        String entityId = body.path("entityId").asText("");
        String accountId = body.path("accountId").asText("");
        String deviceId = body.path("deviceId").asText("");
        if (entityId.isBlank() || accountId.isBlank()) {
            throw new EntityException(400, "MALFORMED_JSON", "ids");
        }
        jdbc.update("INSERT INTO entity (entity_id, entity_type, kyc_risk_tier, display_name) SELECT ?, 'INDIVIDUAL', 'STANDARD', ? WHERE NOT EXISTS (SELECT 1 FROM entity WHERE entity_id = ?)",
                entityId, entityId, entityId);
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM account WHERE account_id = ?", Integer.class, accountId);
        boolean created = existing == null || existing == 0;
        if (created) {
            jdbc.update("INSERT INTO account (account_id, entity_id, opened_utc, rail_status) VALUES (?,?,?, 'OPEN')",
                    accountId, entityId, Timestamp.from(Instant.now()));
        }
        if (!deviceId.isBlank()) {
            jdbc.update("INSERT INTO device (device_id, first_seen_utc, hosting_flag) SELECT ?, ?, FALSE WHERE NOT EXISTS (SELECT 1 FROM device WHERE device_id = ?)",
                    deviceId, Timestamp.from(Instant.now()), deviceId);
        }
        return ResponseEntity.status(created ? 201 : 200).body(Map.of("entityId", entityId, "accountId", accountId, "created", created));
    }

    @GetMapping("/v1/entities/{entityId}/ubos")
    Map<String, Object> ubos(@PathVariable String entityId) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM entity WHERE entity_id = ?", Integer.class, entityId) == 0) {
            throw new EntityException(404, "NOT_FOUND", "unknown entity");
        }
        return Map.of("items", jdbc.queryForList(
                "SELECT parent_entity_id, child_entity_id, depth FROM ubo_link WHERE parent_entity_id = ?", entityId));
    }

    @PostMapping("/v1/onboarding/assess")
    Map<String, Object> assess(@RequestBody JsonNode body) {
        String entityId = body.path("entityId").asText("");
        String type = body.path("entityType").asText("");
        String name = body.path("displayName").asText("").toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9 ]", " ").replaceAll(" +", " ").trim();
        int depth = body.path("uboMaxDepth").asInt();
        List<String> reasons = new ArrayList<>();
        Integer hits = jdbc.queryForObject("SELECT COUNT(*) FROM sanctions_entry WHERE name_norm = ?", Integer.class, name);
        if (hits != null && hits > 0) {
            reasons.add("SANCTIONS");
        }
        if ("TRUST".equals(type)) {
            reasons.add("TRUST");
        }
        if (depth >= 4) {
            reasons.add("UBO_DEPTH");
        }
        return Map.of("entityId", entityId, "review", !reasons.isEmpty(), "reasons", reasons);
    }

    @PostMapping("/v1/sessions/score")
    Map<String, Object> session(@RequestBody JsonNode body) {
        String sessionId = body.path("sessionId").asText("");
        boolean call = body.path("activeVoiceCallDetected").asBoolean();
        jdbc.update("DELETE FROM session_signal WHERE session_id = ?", sessionId);
        jdbc.update("INSERT INTO session_signal (session_id, device_id, account_id, active_voice_call, observed_utc, ip_address) VALUES (?,?,?,?,?,?)",
                sessionId, body.path("deviceId").asText(""), body.path("accountId").asText(""), call,
                Timestamp.from(Instant.now()), body.path("ipAddress").asText(""));
        return Map.of("sessionId", sessionId, "risk", call ? "HIGH" : "LOW", "activeCallNewPayee", false);
    }

    @ExceptionHandler(EntityException.class)
    ResponseEntity<Map<String, Object>> onError(EntityException exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", exception.status);
        body.put("error", exception.error);
        body.put("message", exception.getMessage());
        body.put("path", "/v1/entities");
        return ResponseEntity.status(exception.status).body(body);
    }
}

final class EntityException extends RuntimeException {
    final int status;
    final String error;

    EntityException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }
}
