package com.yitinsun.framl.entityresolution;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EntityTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void resolveAssessAndSession() throws Exception {
        mvc.perform(get("/v1/entities/missing")).andExpect(status().isNotFound());
        mvc.perform(post("/v1/entities/resolve").contentType(MediaType.APPLICATION_JSON)
                .content("{\"entityId\":\"e1\",\"accountId\":\"a1\",\"deviceId\":\"d1\"}")).andExpect(status().isCreated());
        mvc.perform(post("/v1/entities/resolve").contentType(MediaType.APPLICATION_JSON)
                .content("{\"entityId\":\"e1\",\"accountId\":\"a1\",\"deviceId\":\"d1\"}")).andExpect(status().isOk());
        mvc.perform(get("/v1/entities/e1")).andExpect(status().isOk());
        mvc.perform(get("/v1/entities/e1/ubos")).andExpect(status().isOk());
        jdbc.update("INSERT INTO sanctions_entry (entry_id, name_norm, list_name, score_hint) VALUES ('s1','BAD NAME','LAB',1)");
        mvc.perform(post("/v1/onboarding/assess").contentType(MediaType.APPLICATION_JSON)
                .content("{\"entityId\":\"e1\",\"entityType\":\"TRUST\",\"displayName\":\"Bad Name\",\"uboMaxDepth\":5}"))
                .andExpect(jsonPath("$.review").value(true));
        mvc.perform(post("/v1/sessions/score").contentType(MediaType.APPLICATION_JSON)
                .content("{\"sessionId\":\"s1\",\"accountId\":\"a1\",\"deviceId\":\"d1\",\"activeVoiceCallDetected\":true,\"ipAddress\":\"203.0.113.5\"}"))
                .andExpect(jsonPath("$.risk").value("HIGH")).andExpect(jsonPath("$.activeCallNewPayee").value(false));
        mvc.perform(post("/v1/sessions/score").contentType(MediaType.APPLICATION_JSON)
                .content("{\"sessionId\":\"s2\",\"accountId\":\"a1\",\"deviceId\":\"d1\",\"activeVoiceCallDetected\":false,\"ipAddress\":\"1.1.1.1\"}"))
                .andExpect(jsonPath("$.risk").value("LOW"));
        mvc.perform(post("/v1/entities/resolve").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        mvc.perform(get("/health")).andExpect(status().isOk());
    }
}
