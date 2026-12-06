package com.yitinsun.framl.apiedge;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EdgeTest {
    @Autowired
    MockMvc mvc;

    @Test
    void panels() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(get("/v1/panel/command-center")).andExpect(jsonPath("$.championVersion").value("framl-ensemble-v4.2.1"))
                .andExpect(jsonPath("$.decisionCounts.ALLOW").value(0))
                .andExpect(jsonPath("$.decisionCounts.BLOCK").value(0));
        mvc.perform(get("/v1/panel/pipeline-health")).andExpect(jsonPath("$.services[0].port").value(8080))
                .andExpect(jsonPath("$.services[9].port").value(8089));
        mvc.perform(get("/v1/panel/latency-budget")).andExpect(jsonPath("$.totalMs").value(75));
        assertEquals(75, EdgeViews.latency().get("totalMs"));
        assertEquals("DOWN", EdgeViews.pipeline("DOWN", "DOWN", "DOWN", "DOWN").get("kafka"));
        assertEquals(8088, EdgeForward.port("/v1/cases"));
        mvc.perform(post("/v1/framl/score").contentType("application/json").content("{}"))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.fallbackAction").value("ALLOW"));
        mvc.perform(get("/v1/cases")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("UPSTREAM_DOWN"));
        var mapper = new ObjectMapper();
        var body = EdgeViews.commandFrom(
                mapper.readTree("{\"items\":["
                        + "{\"txId\":\"1\",\"action\":\"ALLOW\",\"dispositionCode\":\"FRAML_ALLOW\",\"latencyMs\":1,\"modelVersion\":\"v\"},"
                        + "{\"txId\":\"2\",\"action\":\"STEP_UP_AUTH\",\"dispositionCode\":\"FRAML_STEP_UP\",\"latencyMs\":1,\"modelVersion\":\"v\"},"
                        + "{\"txId\":\"3\",\"action\":\"HOLD_AND_CHALLENGE\",\"dispositionCode\":\"FRAML_APP_MULE_HIGH_RISK\",\"latencyMs\":1,\"modelVersion\":\"v\"},"
                        + "{\"txId\":\"4\",\"action\":\"BLOCK\",\"dispositionCode\":\"FRAML_SANCTIONS_BLOCK\",\"latencyMs\":1,\"modelVersion\":\"v\"},"
                        + "{\"txId\":\"5\",\"action\":\"OTHER\",\"dispositionCode\":\"X\",\"latencyMs\":1,\"modelVersion\":\"v\"}]}"),
                mapper.readTree("{\"items\":[{\"status\":\"OPEN\"},{\"STATUS\":\"OPEN\"},{\"status\":\"CLOSED\"}]}"),
                mapper.readTree("{\"items\":[{},{}]}"));
        assertEquals(2, body.get("openCases"));
        assertEquals(2, body.get("pkycQueueDepth"));
        assertEquals(8081, EdgeForward.port("/v1/framl/score"));
        assertEquals(8082, EdgeForward.port("/v1/rules/evaluate"));
        assertEquals(8082, EdgeForward.port("/v1/lists/sanctions"));
        assertEquals(8083, EdgeForward.port("/v1/features/a/snapshot"));
        assertEquals(8084, EdgeForward.port("/v1/scoring/champion"));
        assertEquals(8085, EdgeForward.port("/v1/graph/rings"));
        assertEquals(8086, EdgeForward.port("/v1/entities/a"));
        assertEquals(8086, EdgeForward.port("/v1/onboarding/assess"));
        assertEquals(8086, EdgeForward.port("/v1/sessions/score"));
        assertEquals(8087, EdgeForward.port("/v1/pkyc/queue"));
        assertEquals(8089, EdgeForward.port("/v1/models"));
        assertEquals(8089, EdgeForward.port("/v1/audits/decisions/t"));
        assertEquals(8081, EdgeForward.port("/v1/unknown"));
    }
}
