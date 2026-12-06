package com.yitinsun.framl.scoring;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
class ScoringApi {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    ScoringApi(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @GetMapping("/health")
    ResponseEntity<Map<String, String>> health() {
        return HealthSupport.health(() -> jdbc.queryForObject("SELECT 1", Integer.class));
    }

    @GetMapping("/v1/scoring/models/{version}/coefficients")
    Map<String, Object> coefficients(@PathVariable String version) {
        var rows = jdbc.queryForList("SELECT coefficients_json FROM model_version WHERE version = ?", version);
        if (rows.isEmpty()) {
            throw new ApiException(404, "NOT_FOUND", "unknown model");
        }
        return Map.of("version", version, "coefficientsJson", String.valueOf(rows.get(0).get("COEFFICIENTS_JSON") == null
                ? rows.get(0).values().iterator().next()
                : rows.get(0).get("COEFFICIENTS_JSON")));
    }

    @PostMapping("/v1/scoring/champion")
    Map<String, Object> champion(@RequestBody JsonNode body) {
        JsonNode routing = body.path("model_routing");
        String version = routing.path("champion_model_version").asText("");
        if (!ChampionScorer.CHAMPION.equals(version)) {
            throw new ApiException(422, "BUSINESS_RULE", "unknown champion");
        }
        JsonNode features = body.path("features");
        if (features.isMissingNode() || features.isNull()) {
            throw new ApiException(400, "MALFORMED_JSON", "features required");
        }
        ChampionScorer.Result result = ChampionScorer.score(FeatureJson.read(features));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("composite_risk_score", result.composite());
        response.put("fraud_ato_app_prob", result.fraud());
        response.put("aml_mule_layering_prob", result.aml());
        response.put("model_version", ChampionScorer.CHAMPION);
        response.put("top_reason_codes", result.topReasons().stream().map(reason -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", reason.code());
            item.put("feature", reason.feature());
            item.put("value", reason.value());
            item.put("shap_contribution", reason.shapContribution());
            item.put("description", reason.description());
            return item;
        }).toList());
        response.put("action", ChampionScorer.action(result));
        response.put("heavy", result.heavy());
        response.put("new_device_and_high_amt", result.newDevice());
        return response;
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> onApi(ApiException exception) {
        return exception.toResponse();
    }

    @ExceptionHandler(com.fasterxml.jackson.core.JsonProcessingException.class)
    ResponseEntity<Map<String, Object>> onJson(Exception exception) {
        return new ApiException(400, "MALFORMED_JSON", "malformed json").toResponse();
    }
}

final class HealthSupport {
    private HealthSupport() {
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

final class ApiException extends RuntimeException {
    private final int status;
    private final String error;

    ApiException(int status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }

    ResponseEntity<Map<String, Object>> toResponse() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("error", error);
        body.put("message", getMessage());
        body.put("path", "/v1/scoring/champion");
        return ResponseEntity.status(status).body(body);
    }
}

final class FeatureJson {
    private FeatureJson() {
    }

    static ChampionScorer.Features read(JsonNode node) {
        return new ChampionScorer.Features(
                node.path("out_tx_count_1h").asInt(),
                node.path("out_amount_sum_24h").asDouble(),
                node.path("in_to_out_ratio_1h").asDouble(),
                node.path("time_since_last_in_sec").asLong(),
                node.path("amount_zscore_90d").asDouble(),
                node.path("is_first_time_beneficiary").asBoolean(),
                node.path("new_device_and_high_amt").asBoolean(),
                node.path("active_call_new_payee").asBoolean(),
                node.path("ip_proxy_or_hosting_flag").asBoolean(),
                node.path("device_shared_cust_7d").asInt(),
                node.path("bene_fan_in_unique_24h").asInt(),
                node.path("min_hops_to_sar_entity").asInt(),
                node.path("gnn_mule_embedding_score").asDouble(),
                node.path("account_age_days").asInt(),
                node.path("sanctions_pep_max_score").asDouble());
    }
}
