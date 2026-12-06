package com.yitinsun.framl.modelgovernance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SpringBootApplication
class FramlModelGovernanceApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlModelGovernanceApplication.class, args);
    }
}

@RestController
class ModelApi {
    private final JdbcTemplate jdbc;

    ModelApi(JdbcTemplate jdbc) {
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

    @GetMapping("/v1/models")
    Map<String, Object> list() {
        return Map.of("items", jdbc.queryForList("SELECT version, role, active FROM model_version"));
    }

    @GetMapping("/v1/models/{version}")
    Map<String, Object> one(@PathVariable String version) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT version, role, active FROM model_version WHERE version = ?", version);
        if (rows.isEmpty()) {
            throw new ModelException(404, "NOT_FOUND", "unknown model");
        }
        return rows.get(0);
    }

    @PostMapping("/v1/models/{version}/promote")
    Map<String, Object> promote(@PathVariable String version) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM model_version WHERE version = ?", Integer.class, version);
        if (count == null || count == 0) {
            throw new ModelException(404, "NOT_FOUND", "unknown model");
        }
        jdbc.update("UPDATE model_version SET role = 'SHADOW', active = FALSE");
        jdbc.update("UPDATE model_version SET role = 'CHAMPION', active = TRUE WHERE version = ?", version);
        return Map.of("version", version, "role", "CHAMPION", "active", true);
    }

    @GetMapping("/v1/audits/decisions/{txId}")
    Map<String, Object> audit(@PathVariable String txId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM decision_audit WHERE tx_id = ?", txId);
        if (rows.isEmpty()) {
            throw new ModelException(404, "NOT_FOUND", "unknown tx");
        }
        return rows.get(0);
    }

    @ExceptionHandler(ModelException.class)
    ResponseEntity<Map<String, Object>> onError(ModelException exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", exception.status);
        body.put("error", exception.error);
        body.put("message", exception.getMessage());
        body.put("path", "/v1/models");
        return ResponseEntity.status(exception.status).body(body);
    }
}

final class ModelException extends RuntimeException {
    final int status;
    final String error;

    ModelException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }
}
