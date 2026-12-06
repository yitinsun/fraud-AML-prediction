package com.yitinsun.framl.paymentgateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentTest {
    private static HttpServer rules;
    private static HttpServer scoring;
    private static HttpServer cases;
    private static final AtomicInteger scoreCalls = new AtomicInteger();

    @BeforeAll
    static void servers() throws Exception {
        rules = HttpServer.create(new InetSocketAddress(0), 0);
        rules.createContext("/v1/rules/evaluate", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String reason = request.contains("BLOCKME") ? "SANCTIONS"
                    : request.contains("CORRIDOR") ? "CORRIDOR"
                    : request.contains("FREEZE") ? "FREEZE" : "NONE";
            String body = "NONE".equals(reason)
                    ? "{\"action\":\"ALLOW\",\"reason\":\"NONE\"}"
                    : "{\"action\":\"BLOCK\",\"reason\":\"" + reason + "\"}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        rules.start();
        scoring = HttpServer.create(new InetSocketAddress(0), 0);
        scoring.createContext("/v1/scoring/champion", exchange -> {
            scoreCalls.incrementAndGet();
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (request.contains("\"tx_id\":\"slow\"")) {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            String body = request.contains("\"tx_id\":\"tx-step\"")
                    ? "{\"composite_risk_score\":0.7,\"fraud_ato_app_prob\":0.2,\"aml_mule_layering_prob\":0.2,\"heavy\":false,\"new_device_and_high_amt\":false,\"top_reason_codes\":[]}"
                    : request.contains("\"tx_id\":\"tx-calm\"")
                    ? "{\"composite_risk_score\":0.1,\"fraud_ato_app_prob\":0.1,\"aml_mule_layering_prob\":0.0,\"heavy\":false,\"new_device_and_high_amt\":false,\"top_reason_codes\":[]}"
                    : "{\"composite_risk_score\":1.0,\"fraud_ato_app_prob\":0.5,\"aml_mule_layering_prob\":0.59,"
                    + "\"heavy\":true,\"new_device_and_high_amt\":false,\"top_reason_codes\":["
                    + "{\"code\":\"RC_ACTIVE_CALL_NEW_PAYEE\",\"feature\":\"active_call_new_payee\",\"value\":1,\"shap_contribution\":0.31,\"description\":\"RC_ACTIVE_CALL_NEW_PAYEE\"}]}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        scoring.start();
        cases = HttpServer.create(new InetSocketAddress(0), 0);
        cases.createContext("/v1/cases", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String body = path.endsWith("/sar-draft") ? "{\"narrative\":\"draft\",\"citedFeatureSnapshotId\":\"fs1\"}"
                    : "{\"caseId\":\"case_1\",\"status\":\"OPEN\"}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(path.endsWith("/sar-draft") ? 200 : 201, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        cases.start();
    }

    @AfterAll
    static void stop() {
        rules.stop(0);
        scoring.stop(0);
        cases.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("framl.clients.rules-guardrail-url", () -> "http://127.0.0.1:" + rules.getAddress().getPort());
        registry.add("framl.clients.scoring-url", () -> "http://127.0.0.1:" + scoring.getAddress().getPort());
        registry.add("framl.clients.case-investigation-url", () -> "http://127.0.0.1:" + cases.getAddress().getPort());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void sampleHoldSanctionsDuplicateTimeoutAndList() throws Exception {
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-hold", "Apex", 4850)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision.action").value("HOLD_AND_CHALLENGE"))
                .andExpect(jsonPath("$.decision.disposition_code").value("FRAML_APP_MULE_HIGH_RISK"));
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-hold", "Apex", 4850)))
                .andExpect(status().isConflict());
        int calls = scoreCalls.get();
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-block", "BLOCKME", 50)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision.action").value("BLOCK"))
                .andExpect(jsonPath("$.decision.disposition_code").value("FRAML_SANCTIONS_BLOCK"));
        org.junit.jupiter.api.Assertions.assertEquals(calls, scoreCalls.get());
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("slow", "Apex", 10)))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.fallbackAction").value("ALLOW"));
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-zero", "Apex", 0)))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/v1/framl/decisions/tx-hold")).andExpect(status().isOk());
        mvc.perform(get("/v1/framl/decisions/missing")).andExpect(status().isNotFound());
        mvc.perform(get("/v1/framl/decisions")).andExpect(status().isOk());
        mvc.perform(get("/v1/framl/decisions").param("limit", "0")).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":{\"transaction\":{\"amount\":10}}}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":{\"transaction\":{\"tx_id\":\"tx-none\",\"amount\":10},\"originator\":{\"account_id\":\"a\"}}}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-corridor", "CORRIDOR", 10)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.decision.disposition_code").value("FRAML_CORRIDOR_BLOCK"));
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-freeze", "FREEZE", 10)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.decision.disposition_code").value("FRAML_ACCOUNT_FREEZE"));
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-step", "Apex", 10)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.decision.action").value("STEP_UP_AUTH"));
        mvc.perform(post("/v1/framl/score").contentType(MediaType.APPLICATION_JSON).content(sample("tx-calm", "Apex", 10)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.decision.action").value("ALLOW"));
    }

    private static String sample(String txId, String name, int amount) {
        return "{\"request_id\":\"req_9988776655\",\"event\":{\"transaction\":{\"tx_id\":\"" + txId
                + "\",\"amount\":" + amount + "},\"originator\":{\"account_id\":\"acct_44109283\"},\"beneficiary\":{\"name\":\""
                + name + "\"}},\"features\":{\"out_tx_count_1h\":3,\"out_amount_sum_24h\":9200,\"in_to_out_ratio_1h\":0.97,"
                + "\"time_since_last_in_sec\":142,\"amount_zscore_90d\":4.82,\"is_first_time_beneficiary\":true,"
                + "\"new_device_and_high_amt\":false,\"active_call_new_payee\":true,\"ip_proxy_or_hosting_flag\":false,"
                + "\"device_shared_cust_7d\":4,\"bene_fan_in_unique_24h\":11,\"min_hops_to_sar_entity\":2,"
                + "\"gnn_mule_embedding_score\":0.89,\"account_age_days\":7,\"sanctions_pep_max_score\":0.04},"
                + "\"model_routing\":{\"champion_model_version\":\"framl-ensemble-v4.2.1\",\"shadow_model_version\":\"framl-transformer-v5.0.0-rc2\"}}";
    }
}
