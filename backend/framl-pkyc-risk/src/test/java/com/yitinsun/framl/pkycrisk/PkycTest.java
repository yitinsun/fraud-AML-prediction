package com.yitinsun.framl.pkycrisk;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PkycTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void rescoreUsesAccountAge() throws Exception {
        mvc.perform(get("/v1/pkyc/missing/rating")).andExpect(status().isNotFound());
        mvc.perform(post("/v1/pkyc/e1/rescore")).andExpect(jsonPath("$.tier").value("STANDARD"));
        jdbc.update("INSERT INTO rescore_queue (entity_id, reason, queued_utc) VALUES ('e2','NEW_ACCOUNT',?)", Timestamp.from(Instant.now()));
        jdbc.update("""
                INSERT INTO feature_snapshot (feature_snapshot_id, account_id, as_of_utc, out_tx_count_1h, out_amount_sum_24h,
                in_to_out_ratio_1h, time_since_last_in_sec, amount_zscore_90d, is_first_time_beneficiary, new_device_and_high_amt,
                active_call_new_payee, ip_proxy_or_hosting_flag, device_shared_cust_7d, bene_fan_in_unique_24h, min_hops_to_sar_entity,
                gnn_mule_embedding_score, account_age_days, sanctions_pep_max_score)
                VALUES ('fs','e2',?,0,0,0,-1,0,FALSE,FALSE,FALSE,FALSE,0,0,-1,0,7,0)
                """, Timestamp.from(Instant.now()));
        mvc.perform(post("/v1/pkyc/e2/rescore")).andExpect(jsonPath("$.tier").value("HIGH"));
        mvc.perform(get("/v1/pkyc/queue")).andExpect(status().isOk());
        mvc.perform(get("/v1/pkyc/e2/rating")).andExpect(status().isOk());
        mvc.perform(get("/health")).andExpect(status().isOk());
    }
}
