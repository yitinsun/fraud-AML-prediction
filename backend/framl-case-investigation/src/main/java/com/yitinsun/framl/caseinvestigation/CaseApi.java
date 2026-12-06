package com.yitinsun.framl.caseinvestigation;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@SpringBootApplication
class FramlCaseInvestigationApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlCaseInvestigationApplication.class, args);
    }
}

@RestController
class CaseApi {
    private static final Set<String> OUTCOMES = Set.of("CONFIRMED", "FALSE_POSITIVE", "ESCALATED");
    private final JdbcTemplate jdbc;

    CaseApi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/health")
    ResponseEntity<Map<String, String>> health() {
        return CaseSupport.health(() -> jdbc.queryForObject("SELECT 1", Integer.class));
    }

    @GetMapping("/v1/cases")
    Map<String, Object> list() {
        return Map.of("items", jdbc.queryForList("SELECT case_id, tx_id, status, queue_name FROM framl_case"));
    }

    @PostMapping("/v1/cases")
    ResponseEntity<Map<String, Object>> open(@RequestBody JsonNode body) {
        String txId = body.path("txId").asText("");
        if (txId.isBlank()) {
            throw new CaseException(400, "MALFORMED_JSON", "txId");
        }
        Integer open = jdbc.queryForObject(
                "SELECT COUNT(*) FROM framl_case WHERE tx_id = ? AND status = 'OPEN'", Integer.class, txId);
        if (open != null && open > 0) {
            throw new CaseException(409, "DUPLICATE", "open case exists");
        }
        String id = "case_" + UUID.randomUUID().toString().replace("-", "");
        String queue = body.path("queueName").asText("PRIORITY_FRAML_INVESTIGATIONS");
        jdbc.update("INSERT INTO framl_case (case_id, tx_id, status, queue_name) VALUES (?,?, 'OPEN', ?)", id, txId, queue);
        return ResponseEntity.status(201).body(Map.of("caseId", id, "txId", txId, "status", "OPEN", "queueName", queue));
    }

    @GetMapping("/v1/cases/{caseId}")
    Map<String, Object> get(@PathVariable String caseId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM framl_case WHERE case_id = ?", caseId);
        if (rows.isEmpty()) {
            throw new CaseException(404, "NOT_FOUND", "unknown case");
        }
        return rows.get(0);
    }

    @PostMapping("/v1/cases/{caseId}/dispositions")
    Map<String, Object> disposition(@PathVariable String caseId, @RequestBody JsonNode body) {
        require(caseId);
        String outcome = body.path("outcome").asText("");
        if (!OUTCOMES.contains(outcome)) {
            throw new CaseException(422, "BUSINESS_RULE", "outcome");
        }
        jdbc.update("INSERT INTO disposition (case_id, outcome, noted_utc) VALUES (?,?,?)",
                caseId, outcome, Timestamp.from(Instant.now()));
        return Map.of("caseId", caseId, "outcome", outcome);
    }

    @PostMapping("/v1/cases/{caseId}/sar-draft")
    Map<String, Object> draft(@PathVariable String caseId) {
        Map<String, Object> row = require(caseId);
        String txId = String.valueOf(row.getOrDefault("TX_ID", row.get("tx_id")));
        List<Map<String, Object>> audits = jdbc.queryForList(
                "SELECT feature_snapshot_id, reason_json FROM decision_audit WHERE tx_id = ?", txId);
        if (audits.isEmpty()) {
            throw new CaseException(422, "BUSINESS_RULE", "missing snapshot");
        }
        String snapshot = String.valueOf(audits.get(0).getOrDefault("FEATURE_SNAPSHOT_ID", audits.get(0).get("feature_snapshot_id")));
        List<Map<String, Object>> decisions = jdbc.queryForList("SELECT action FROM decision WHERE tx_id = ?", txId);
        String action = decisions.isEmpty() ? "ALLOW" : String.valueOf(decisions.get(0).getOrDefault("ACTION", decisions.get(0).get("action")));
        String narrative = "Case " + caseId + " transaction " + txId + " action " + action + ". Snapshot " + snapshot + ". Reasons: "
                + audits.get(0).getOrDefault("REASON_JSON", audits.get(0).get("reason_json")) + ".";
        jdbc.update("DELETE FROM sar_draft WHERE case_id = ?", caseId);
        jdbc.update("INSERT INTO sar_draft (case_id, narrative, cited_feature_snapshot_id) VALUES (?,?,?)",
                caseId, narrative, snapshot);
        return Map.of("caseId", caseId, "narrative", narrative, "citedFeatureSnapshotId", snapshot);
    }

    private Map<String, Object> require(String caseId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM framl_case WHERE case_id = ?", caseId);
        if (rows.isEmpty()) {
            throw new CaseException(404, "NOT_FOUND", "unknown case");
        }
        return rows.get(0);
    }

    @ExceptionHandler(CaseException.class)
    ResponseEntity<Map<String, Object>> onError(CaseException exception) {
        return exception.response();
    }
}

final class CaseSupport {
    private CaseSupport() {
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

final class CaseException extends RuntimeException {
    private final int status;
    private final String error;

    CaseException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }

    ResponseEntity<Map<String, Object>> response() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("error", error);
        body.put("message", getMessage());
        body.put("path", "/v1/cases");
        return ResponseEntity.status(status).body(body);
    }
}
