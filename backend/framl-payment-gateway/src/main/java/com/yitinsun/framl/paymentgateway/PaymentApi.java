package com.yitinsun.framl.paymentgateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SpringBootApplication
@EnableScheduling
class FramlPaymentGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlPaymentGatewayApplication.class, args);
    }
}

@RestController
class PaymentApi {
    private final PaymentService service;

    PaymentApi(PaymentService service) {
        this.service = service;
    }

    @GetMapping("/health")
    ResponseEntity<Map<String, String>> health() {
        return service.health();
    }

    @PostMapping("/v1/framl/score")
    ResponseEntity<String> score(@RequestBody String body) {
        return service.score(body, Instant.now());
    }

    @GetMapping("/v1/framl/decisions/{txId}")
    ResponseEntity<String> one(@PathVariable String txId) {
        return service.one(txId);
    }

    @GetMapping("/v1/framl/decisions")
    ResponseEntity<String> list(@RequestParam(name = "limit", defaultValue = "50") int limit) {
        return service.list(limit);
    }

    @ExceptionHandler(PayException.class)
    ResponseEntity<String> onError(PayException exception) {
        return exception.response();
    }
}

@Service
class PaymentService {
    static final String CHAMPION = "framl-ensemble-v4.2.1";
    static final String SHADOW = "framl-transformer-v5.0.0-rc2";
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final ObjectProvider<KafkaTemplate<String, String>> kafka;
    private final String rulesUrl;
    private final String scoringUrl;
    private final String caseUrl;
    private final String featureUrl;
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofMillis(1000))
            .build();

    PaymentService(JdbcTemplate jdbc, ObjectMapper mapper, ObjectProvider<KafkaTemplate<String, String>> kafka,
                   @org.springframework.beans.factory.annotation.Value("${framl.clients.rules-guardrail-url:http://localhost:8082}") String rulesUrl,
                   @org.springframework.beans.factory.annotation.Value("${framl.clients.scoring-url:http://localhost:8084}") String scoringUrl,
                   @org.springframework.beans.factory.annotation.Value("${framl.clients.case-investigation-url:http://localhost:8088}") String caseUrl,
                   @org.springframework.beans.factory.annotation.Value("${framl.clients.feature-store-url:http://localhost:8083}") String featureUrl) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.kafka = kafka;
        this.rulesUrl = rulesUrl;
        this.scoringUrl = scoringUrl;
        this.caseUrl = caseUrl;
        this.featureUrl = featureUrl;
    }

    ResponseEntity<Map<String, String>> health() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("status", "UP"));
        } catch (RuntimeException exception) {
            return ResponseEntity.status(503).body(Map.of("status", "DOWN"));
        }
    }

    ResponseEntity<String> score(String raw, Instant started) {
        JsonNode body;
        try {
            body = mapper.readTree(raw);
        } catch (Exception exception) {
            throw new PayException(400, "MALFORMED_JSON", "malformed json");
        }
        String txId = body.path("event").path("transaction").path("tx_id").asText("");
        if (txId.isBlank()) {
            throw new PayException(400, "MALFORMED_JSON", "missing tx_id");
        }
        if (body.path("event").path("transaction").path("amount").asDouble() <= 0) {
            throw new PayException(422, "BUSINESS_RULE", "amount");
        }
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM payment_event WHERE tx_id = ?", Integer.class, txId);
        if (existing != null && existing > 0) {
            throw new PayException(409, "DUPLICATE", "duplicate tx");
        }
        JsonNode features = body.path("features");
        String accountId = body.path("event").path("originator").path("account_id").asText("");
        if (features.isMissingNode() || features.isNull() || features.isEmpty()) {
            String loaded = quietGet(featureUrl + "/v1/features/" + accountId + "/snapshot");
            if (loaded == null) {
                throw new PayException(422, "BUSINESS_RULE", "features required");
            }
            try {
                features = mapper.readTree(loaded);
            } catch (Exception exception) {
                throw new PayException(422, "BUSINESS_RULE", "features required");
            }
            ((ObjectNode) body).set("features", features);
        } else {
            quietPut(featureUrl + "/v1/features/" + accountId + "/snapshot", features.toString());
        }
        String snapshotId = features.path("feature_snapshot_id").asText("");
        if (snapshotId.isBlank()) {
            snapshotId = "fs_" + body.path("event").path("originator").path("account_id").asText("acct") + "_" + started.toEpochMilli();
        }
        jdbc.update("INSERT INTO payment_event (tx_id, payload_json, received_utc) VALUES (?,?,?)",
                txId, raw, Timestamp.from(started));
        publish("framl.payments.inbound.v1", body.path("event").path("originator").path("account_id").asText(txId), raw);
        JsonNode rules;
        try {
            ObjectNode ruleBody = mapper.createObjectNode();
            ruleBody.set("event", body.path("event"));
            ruleBody.put("sanctionsPepMaxScore", features.path("sanctions_pep_max_score").asDouble());
            rules = mapper.readTree(call(rulesUrl + "/v1/rules/evaluate", ruleBody.toString(), 2000));
        } catch (Exception exception) {
            return sla(txId, "ALLOW", started, snapshotId);
        }
        if ("BLOCK".equals(rules.path("action").asText())) {
            String reason = rules.path("reason").asText("SANCTIONS");
            String disposition = switch (reason) {
                case "CORRIDOR" -> "FRAML_CORRIDOR_BLOCK";
                case "FREEZE" -> "FRAML_ACCOUNT_FREEZE";
                default -> "FRAML_SANCTIONS_BLOCK";
            };
            return finish(body, txId, "BLOCK", disposition, false, started, snapshotId, null, true);
        }
        JsonNode scored;
        try {
            scored = mapper.readTree(call(scoringUrl + "/v1/scoring/champion", body.toString(), 50));
        } catch (Exception exception) {
            return sla(txId, "ALLOW", started, snapshotId);
        }
        String action = mapAction(scored);
        String disposition = switch (action) {
            case "HOLD_AND_CHALLENGE" -> "FRAML_APP_MULE_HIGH_RISK";
            case "STEP_UP_AUTH" -> "FRAML_STEP_UP";
            default -> "FRAML_ALLOW";
        };
        return finish(body, txId, action, disposition, false, started, snapshotId, scored, false);
    }

    private ResponseEntity<String> sla(String txId, String action, Instant started, String snapshotId) {
        save(txId, action, "FRAML_SLA_FALLBACK", elapsed(started), true, false);
        saveAudit(txId, snapshotId, "{}");
        return new PayException(504, "SCORE_SLA", "SCORE_SLA").withFallback(action).response();
    }

    private ResponseEntity<String> finish(JsonNode body, String txId, String action, String disposition, boolean fallback,
                                          Instant started, String snapshotId, JsonNode scored, boolean rulesBlock) {
        save(txId, action, disposition, elapsed(started), fallback, false);
        String reasons = scored == null ? "[]" : scored.path("top_reason_codes").toString();
        saveAudit(txId, snapshotId, reasons);
        boolean published = publish("framl.decisions.audit.v1", txId, reasons);
        if (published) {
            jdbc.update("UPDATE decision SET audit_published = TRUE WHERE tx_id = ?", txId);
        }
        boolean openCase = "HOLD_AND_CHALLENGE".equals(action) || "BLOCK".equals(action);
        if (openCase) {
            try {
                String created = call(caseUrl + "/v1/cases",
                        "{\"txId\":\"" + txId + "\",\"queueName\":\"PRIORITY_FRAML_INVESTIGATIONS\"}", 20);
                String caseId = mapper.readTree(created).path("caseId").asText("");
                if (!caseId.isBlank()) {
                    call(caseUrl + "/v1/cases/" + caseId + "/sar-draft", "{}", 20);
                }
            } catch (Exception exception) {
                // score still returns
            }
        }
        applyShadow(txId);
        return ResponseEntity.ok(responseJson(body, txId, action, disposition, elapsed(started), snapshotId, scored, rulesBlock));
    }

    void applyShadow(String txId) {
        Thread.startVirtualThread(() -> jdbc.update("UPDATE decision SET shadow_version = ? WHERE tx_id = ?", SHADOW, txId));
    }

    @Scheduled(fixedDelay = 5000)
    public void republish() {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT tx_id FROM decision WHERE audit_published = FALSE");
        for (Map<String, Object> row : rows) {
            String txId = String.valueOf(row.getOrDefault("TX_ID", row.get("tx_id")));
            if (publish("framl.decisions.audit.v1", txId, "{}")) {
                jdbc.update("UPDATE decision SET audit_published = TRUE WHERE tx_id = ?", txId);
            }
        }
    }

    ResponseEntity<String> one(String txId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT action, disposition_code, latency_ms, model_version FROM decision WHERE tx_id = ?", txId);
        if (rows.isEmpty()) {
            throw new PayException(404, "NOT_FOUND", "unknown tx");
        }
        Map<String, Object> row = rows.get(0);
        return ResponseEntity.ok("{\"txId\":\"" + txId + "\",\"action\":\"" + val(row, "ACTION", "action")
                + "\",\"dispositionCode\":\"" + val(row, "DISPOSITION_CODE", "disposition_code") + "\"}");
    }

    ResponseEntity<String> list(int limit) {
        if (limit < 1 || limit > 200) {
            throw new PayException(422, "BUSINESS_RULE", "limit");
        }
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT tx_id, action, disposition_code, latency_ms, model_version FROM decision");
        StringBuilder builder = new StringBuilder("{\"items\":[");
        int count = 0;
        for (Map<String, Object> row : rows) {
            if (count == limit) {
                break;
            }
            if (count > 0) {
                builder.append(',');
            }
            builder.append("{\"txId\":\"").append(val(row, "TX_ID", "tx_id"))
                    .append("\",\"action\":\"").append(val(row, "ACTION", "action"))
                    .append("\",\"dispositionCode\":\"").append(val(row, "DISPOSITION_CODE", "disposition_code"))
                    .append("\",\"latencyMs\":").append(val(row, "LATENCY_MS", "latency_ms"))
                    .append(",\"modelVersion\":\"").append(val(row, "MODEL_VERSION", "model_version")).append("\"}");
            count++;
        }
        builder.append("]}");
        return ResponseEntity.ok(builder.toString());
    }

    private String responseJson(JsonNode body, String txId, String action, String disposition, double latency,
                                String snapshotId, JsonNode scored, boolean rulesBlock) {
        String challenge = switch (action) {
            case "HOLD_AND_CHALLENGE" -> "COOLING_OFF_WARNING_AND_OUT_OF_BAND_CALLBACK";
            case "STEP_UP_AUTH" -> "STEP_UP_AUTH";
            default -> "NONE";
        };
        String queue = switch (action) {
            case "HOLD_AND_CHALLENGE" -> "PRIORITY_FRAML_INVESTIGATIONS";
            case "STEP_UP_AUTH" -> "FRAUD_STEP_UP";
            case "BLOCK" -> "SANCTIONS_REVIEW";
            default -> "NONE";
        };
        double composite = scored == null ? 1 : scored.path("composite_risk_score").asDouble();
        double fraud = scored == null ? 0 : scored.path("fraud_ato_app_prob").asDouble();
        double aml = scored == null ? 0 : scored.path("aml_mule_layering_prob").asDouble();
        String reasons = scored == null ? "[]" : scored.path("top_reason_codes").toString();
        boolean graph = reasons.contains("RC_GRAPH_MULE_TOPOLOGY");
        boolean open = "HOLD_AND_CHALLENGE".equals(action) || "BLOCK".equals(action);
        return "{\"request_id\":\"" + body.path("request_id").asText("") + "\",\"tx_id\":\"" + txId
                + "\",\"latency_ms\":" + latency + ",\"decision\":{\"action\":\"" + action
                + "\",\"disposition_code\":\"" + disposition + "\",\"challenge_type\":\"" + challenge
                + "\",\"routing_queue\":\"" + queue + "\"},\"scores\":{\"composite_risk_score\":" + composite
                + ",\"fraud_ato_app_prob\":" + fraud + ",\"aml_mule_layering_prob\":" + aml
                + ",\"sanctions_rule_triggered\":" + rulesBlock + "},\"explainability\":{\"model_version\":\""
                + CHAMPION + "\",\"feature_snapshot_id\":\"" + snapshotId + "\",\"top_reason_codes\":" + reasons
                + "},\"downstream_triggers\":{\"create_aml_case\":" + open + ",\"auto_draft_sar_dossier\":" + open
                + ",\"publish_consortium_mule_signal\":" + graph + "}}";
    }

    private static String mapAction(JsonNode scored) {
        double composite = scored.path("composite_risk_score").asDouble();
        boolean heavy = scored.path("heavy").asBoolean();
        boolean device = scored.path("new_device_and_high_amt").asBoolean();
        if (composite >= 0.85 && heavy) {
            return "HOLD_AND_CHALLENGE";
        }
        if (composite >= 0.65 || device) {
            return "STEP_UP_AUTH";
        }
        return "ALLOW";
    }

    private String quietGet(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(2000)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                return null;
            }
            return response.body();
        } catch (Exception exception) {
            return null;
        }
    }

    private void quietPut(String url, String json) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(2000))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception exception) {
            // request features remain authoritative
        }
    }

    private String call(String url, String json, int timeoutMs) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 500) {
                throw new PayException(504, "SCORE_SLA", "upstream");
            }
            if (response.statusCode() >= 400) {
                throw new PayException(response.statusCode(), "BUSINESS_RULE", "upstream");
            }
            return response.body();
        } catch (PayException exception) {
            throw exception;
        } catch (HttpTimeoutException exception) {
            throw new PayException(504, "SCORE_SLA", "SCORE_SLA");
        } catch (Exception exception) {
            throw new PayException(504, "SCORE_SLA", "SCORE_SLA");
        }
    }

    private boolean publish(String topic, String key, String value) {
        KafkaTemplate<String, String> template = kafka.getIfAvailable();
        if (template == null) {
            return false;
        }
        try {
            template.send(topic, key, value);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private void save(String txId, String action, String disposition, double latency, boolean fallback, boolean published) {
        jdbc.update("""
                INSERT INTO decision (tx_id, action, disposition_code, latency_ms, model_version, shadow_version, fallback, audit_published)
                VALUES (?,?,?,?,?,?,?,?)
                """, txId, action, disposition, latency, CHAMPION, null, fallback, published);
    }

    private void saveAudit(String txId, String snapshotId, String reasons) {
        jdbc.update("DELETE FROM decision_audit WHERE tx_id = ?", txId);
        jdbc.update("INSERT INTO decision_audit (tx_id, feature_snapshot_id, reason_json, written_utc) VALUES (?,?,?,?)",
                txId, snapshotId, "{\"reasons\":" + reasons + "}", Timestamp.from(Instant.now()));
    }

    private static double elapsed(Instant started) {
        return Math.round(Duration.between(started, Instant.now()).toNanos() / 1_000_000.0 * 10) / 10.0;
    }

    private static Object val(Map<String, Object> row, String upper, String lower) {
        return row.containsKey(upper) ? row.get(upper) : row.get(lower);
    }
}

class PayException extends RuntimeException {
    private final int status;
    private final String error;
    private String fallback;

    PayException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }

    PayException withFallback(String action) {
        this.fallback = action;
        return this;
    }

    ResponseEntity<String> response() {
        String extra = fallback == null ? "" : ",\"fallbackAction\":\"" + fallback + "\"";
        String body = "{\"status\":" + status + ",\"error\":\"" + error + "\",\"message\":\"" + getMessage()
                + "\",\"path\":\"/v1/framl/score\"" + extra + "}";
        return ResponseEntity.status(status).body(body);
    }
}
