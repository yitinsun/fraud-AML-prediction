package com.yitinsun.framl.featurestore;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FeatureTest {
    @Autowired
    MockMvc mvc;

    @Test
    void roundTripsFifteenColumns() throws Exception {
        String body = """
                {"feature_snapshot_id":"fs1","out_tx_count_1h":3,"out_amount_sum_24h":9200,
                "in_to_out_ratio_1h":0.97,"time_since_last_in_sec":142,"amount_zscore_90d":4.82,
                "is_first_time_beneficiary":true,"new_device_and_high_amt":false,"active_call_new_payee":true,
                "ip_proxy_or_hosting_flag":false,"device_shared_cust_7d":4,"bene_fan_in_unique_24h":11,
                "min_hops_to_sar_entity":2,"gnn_mule_embedding_score":0.89,"account_age_days":7,
                "sanctions_pep_max_score":0.04}
                """;
        mvc.perform(put("/v1/features/acct_1/snapshot").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.out_tx_count_1h").value(3))
                .andExpect(jsonPath("$.active_call_new_payee").value(true))
                .andExpect(jsonPath("$.gnn_mule_embedding_score").value(0.89));
        mvc.perform(get("/v1/features/missing/snapshot")).andExpect(status().isNotFound());
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(put("/v1/features/acct_2/snapshot").contentType(MediaType.APPLICATION_JSON)
                .content(body.replace("fs1", ""))).andExpect(status().isOk());
        assertEquals(503, FeatureSupport.health(() -> { throw new IllegalStateException("x"); }).getStatusCode().value());
        assertEquals(15, FeatureApi.COLUMNS.length);
    }
}
