package com.yitinsun.framl.modelgovernance;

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
class ModelTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void promoteAndAudit() throws Exception {
        mvc.perform(get("/v1/models")).andExpect(status().isOk());
        mvc.perform(get("/v1/models/missing")).andExpect(status().isNotFound());
        mvc.perform(post("/v1/models/missing/promote")).andExpect(status().isNotFound());
        mvc.perform(post("/v1/models/framl-transformer-v5.0.0-rc2/promote"))
                .andExpect(jsonPath("$.role").value("CHAMPION"));
        mvc.perform(get("/v1/audits/decisions/missing")).andExpect(status().isNotFound());
        jdbc.update("INSERT INTO decision_audit (tx_id, feature_snapshot_id, reason_json, written_utc) VALUES ('tx1','fs','{}',?)",
                Timestamp.from(Instant.now()));
        mvc.perform(get("/v1/audits/decisions/tx1")).andExpect(status().isOk());
        mvc.perform(get("/health")).andExpect(status().isOk());
    }
}
