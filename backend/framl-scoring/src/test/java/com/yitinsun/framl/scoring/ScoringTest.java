package com.yitinsun.framl.scoring;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScoringTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void sampleFeaturesHold() {
        ChampionScorer.Features features = new ChampionScorer.Features(
                3, 9200, 0.97, 142, 4.82, true, false, true, false, 4, 11, 2, 0.89, 7, 0.04);
        ChampionScorer.Result result = ChampionScorer.score(features);
        assertEquals("HOLD_AND_CHALLENGE", ChampionScorer.action(result));
        assertEquals("FRAML_APP_MULE_HIGH_RISK", ChampionScorer.disposition(ChampionScorer.action(result)));
        assertEquals("COOLING_OFF_WARNING_AND_OUT_OF_BAND_CALLBACK", ChampionScorer.challenge("HOLD_AND_CHALLENGE"));
        assertEquals("PRIORITY_FRAML_INVESTIGATIONS", ChampionScorer.queue("HOLD_AND_CHALLENGE"));
        assertEquals("NONE", ChampionScorer.challenge("ALLOW"));
        assertEquals("FRAUD_STEP_UP", ChampionScorer.queue("STEP_UP_AUTH"));
        assertEquals("SANCTIONS_REVIEW", ChampionScorer.queue("BLOCK"));
        assertTrue(result.composite() >= 0.85);
    }

    @Test
    void lowScoreAllowsAndNewDeviceStepsUp() {
        ChampionScorer.Features calm = new ChampionScorer.Features(
                0, 10, 0.1, 99999, 0.2, false, false, false, false, 0, 1, -1, 0.1, 400, 0.0);
        assertEquals("ALLOW", ChampionScorer.action(ChampionScorer.score(calm)));
        ChampionScorer.Features device = new ChampionScorer.Features(
                0, 10, 0.1, 99999, 0.2, false, true, false, false, 0, 1, -1, 0.1, 400, 0.0);
        assertEquals("STEP_UP_AUTH", ChampionScorer.action(ChampionScorer.score(device)));
        assertEquals("FRAML_STEP_UP", ChampionScorer.disposition("STEP_UP_AUTH"));
        assertEquals("FRAML_ALLOW", ChampionScorer.disposition("ALLOW"));
    }

    @Test
    void healthAndChampionEndpoint() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        String body = """
                {"features":{"out_tx_count_1h":3,"out_amount_sum_24h":9200,"in_to_out_ratio_1h":0.97,
                "time_since_last_in_sec":142,"amount_zscore_90d":4.82,"is_first_time_beneficiary":true,
                "new_device_and_high_amt":false,"active_call_new_payee":true,"ip_proxy_or_hosting_flag":false,
                "device_shared_cust_7d":4,"bene_fan_in_unique_24h":11,"min_hops_to_sar_entity":2,
                "gnn_mule_embedding_score":0.89,"account_age_days":7,"sanctions_pep_max_score":0.04},
                "model_routing":{"champion_model_version":"framl-ensemble-v4.2.1","shadow_model_version":"framl-transformer-v5.0.0-rc2"}}
                """;
        mvc.perform(post("/v1/scoring/champion").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("HOLD_AND_CHALLENGE"));
        mvc.perform(post("/v1/scoring/champion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"model_routing\":{\"champion_model_version\":\"other\"},\"features\":{}}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/v1/scoring/champion").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/v1/scoring/models/framl-ensemble-v4.2.1/coefficients"))
                .andExpect(status().isOk());
        mvc.perform(get("/v1/scoring/models/missing/coefficients")).andExpect(status().isNotFound());
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM model_version", Integer.class) >= 2);
        assertEquals(503, HealthSupport.health(() -> {
            throw new IllegalStateException("down");
        }).getStatusCode().value());
    }
}
