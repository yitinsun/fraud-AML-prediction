package com.yitinsun.framl.rulesguardrail;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@SpringBootApplication
class FramlRulesGuardrailApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlRulesGuardrailApplication.class, args);
    }
}

@RestController
class RulesApi {
    private final JdbcTemplate jdbc;

    RulesApi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/health")
    ResponseEntity<Map<String, String>> health() {
        return RulesSupport.health(() -> jdbc.queryForObject("SELECT 1", Integer.class));
    }

    @PostMapping("/v1/rules/evaluate")
    Map<String, String> evaluate(@RequestBody JsonNode body) {
        return RulesSupport.evaluate(jdbc, body);
    }

    @GetMapping("/v1/lists/sanctions")
    Map<String, Object> sanctions() {
        return Map.of("items", jdbc.queryForList("SELECT entry_id, name_norm, list_name, score_hint FROM sanctions_entry"));
    }

    @PostMapping("/v1/lists/sanctions")
    ResponseEntity<Map<String, Object>> create(@RequestBody JsonNode body) {
        String name = RulesSupport.normalize(body.path("nameNorm").asText(""));
        if (name.isBlank()) {
            throw new RulesException(400, "MALFORMED_JSON", "name required");
        }
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM sanctions_entry WHERE name_norm = ?", Integer.class, name);
        if (count != null && count > 0) {
            throw new RulesException(409, "DUPLICATE", "duplicate name");
        }
        String id = "ent_" + UUID.randomUUID().toString().replace("-", "");
        String list = body.path("listName").asText("LAB");
        double hint = body.path("scoreHint").asDouble(1.0);
        jdbc.update("INSERT INTO sanctions_entry (entry_id, name_norm, list_name, score_hint) VALUES (?,?,?,?)",
                id, name, list, hint);
        return ResponseEntity.status(201).body(Map.of("entryId", id, "nameNorm", name, "listName", list, "scoreHint", hint));
    }

    @GetMapping("/v1/lists/corridors")
    Map<String, Object> corridors() {
        return Map.of("items", jdbc.queryForList("SELECT corridor_id, country_code, blocked FROM corridor_rule"));
    }

    @ExceptionHandler(RulesException.class)
    ResponseEntity<Map<String, Object>> onError(RulesException exception) {
        return exception.response();
    }
}

final class RulesSupport {
    private RulesSupport() {
    }

    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String upper = value.toUpperCase(Locale.ROOT);
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == ' ') {
                builder.append(c);
            }
        }
        return builder.toString().trim().replaceAll(" +", " ");
    }

    static Map<String, String> evaluate(JdbcTemplate jdbc, JsonNode body) {
        JsonNode event = body.path("event");
        String name = normalize(event.path("beneficiary").path("name").asText(""));
        double score = body.path("sanctionsPepMaxScore").asDouble(0);
        String country = normalize(event.path("beneficiary").path("institution_country").asText(""));
        String account = event.path("originator").path("account_id").asText("");
        if (!name.isBlank()) {
            Integer hits = jdbc.queryForObject("SELECT COUNT(*) FROM sanctions_entry WHERE name_norm = ?", Integer.class, name);
            if (hits != null && hits > 0) {
                return Map.of("action", "BLOCK", "reason", "SANCTIONS");
            }
        }
        if (score >= 0.92) {
            return Map.of("action", "BLOCK", "reason", "SANCTIONS");
        }
        if (!country.isBlank()) {
            Integer blocked = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM corridor_rule WHERE country_code = ? AND blocked = TRUE", Integer.class, country);
            if (blocked != null && blocked > 0) {
                return Map.of("action", "BLOCK", "reason", "CORRIDOR");
            }
        }
        Integer frozen = jdbc.queryForObject("SELECT COUNT(*) FROM freeze WHERE account_id = ?", Integer.class, account);
        if (frozen != null && frozen > 0) {
            return Map.of("action", "BLOCK", "reason", "FREEZE");
        }
        return Map.of("action", "ALLOW", "reason", "NONE");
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

final class RulesException extends RuntimeException {
    private final int status;
    private final String error;

    RulesException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }

    ResponseEntity<Map<String, Object>> response() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("error", error);
        body.put("message", getMessage());
        body.put("path", "/v1/rules/evaluate");
        return ResponseEntity.status(status).body(body);
    }
}
