package com.yitinsun.framl.caseinvestigation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CaseTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void caseLifecycleAndSarCitation() throws Exception {
        mvc.perform(get("/v1/cases/missing")).andExpect(status().isNotFound());
        String created = mvc.perform(post("/v1/cases").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"txId\":\"tx1\",\"queueName\":\"PRIORITY_FRAML_INVESTIGATIONS\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String caseId = created.split("\"caseId\":\"")[1].split("\"")[0];
        mvc.perform(post("/v1/cases").contentType(MediaType.APPLICATION_JSON).content("{\"txId\":\"tx1\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/v1/cases/" + caseId + "/sar-draft")).andExpect(status().isUnprocessableEntity());
        jdbc.update("INSERT INTO decision (tx_id, action, disposition_code, latency_ms, model_version, fallback, audit_published) VALUES ('tx1','HOLD_AND_CHALLENGE','FRAML_APP_MULE_HIGH_RISK',1,'framl-ensemble-v4.2.1',FALSE,FALSE)");
        jdbc.update("INSERT INTO decision_audit (tx_id, feature_snapshot_id, reason_json, written_utc) VALUES ('tx1','fs_cited','{}',?)",
                Timestamp.from(Instant.now()));
        mvc.perform(post("/v1/cases/" + caseId + "/sar-draft"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citedFeatureSnapshotId").value("fs_cited"))
                .andExpect(jsonPath("$.narrative").value(org.hamcrest.Matchers.containsString("fs_cited")));
        mvc.perform(post("/v1/cases/" + caseId + "/dispositions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"outcome\":\"CONFIRMED\"}")).andExpect(status().isOk());
        mvc.perform(post("/v1/cases/" + caseId + "/dispositions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"outcome\":\"NOPE\"}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/v1/cases")).andExpect(status().isOk());
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(post("/v1/cases").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        assertEquals(503, CaseSupport.health(() -> { throw new IllegalStateException("x"); }).getStatusCode().value());
    }
}
