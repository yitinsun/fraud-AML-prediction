package com.yitinsun.framl.rulesguardrail;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
class RulesTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void blocksInPriorityOrderAndAllowsOtherwise() throws Exception {
        assertEquals("APEX DIGITALASSETS LLC", RulesSupport.normalize("Apex Digital-Assets, LLC"));
        jdbc.update("INSERT INTO sanctions_entry (entry_id, name_norm, list_name, score_hint) VALUES ('ent_1','APEX DIGITAL ASSETS LLC','LAB',1)");
        jdbc.update("INSERT INTO corridor_rule (corridor_id, country_code, blocked) VALUES ('c1','IR', TRUE)");
        jdbc.update("INSERT INTO freeze (account_id, reason) VALUES ('acct_frozen','lab')");
        mvc.perform(post("/v1/rules/evaluate").contentType(MediaType.APPLICATION_JSON).content(body("Apex Digital Assets LLC", "US", "acct_1", 0.1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reason").value("SANCTIONS"));
        mvc.perform(post("/v1/rules/evaluate").contentType(MediaType.APPLICATION_JSON).content(body("Clean Name", "US", "acct_1", 0.95)))
                .andExpect(jsonPath("$.reason").value("SANCTIONS"));
        mvc.perform(post("/v1/rules/evaluate").contentType(MediaType.APPLICATION_JSON).content(body("Clean Name", "IR", "acct_1", 0.1)))
                .andExpect(jsonPath("$.reason").value("CORRIDOR"));
        mvc.perform(post("/v1/rules/evaluate").contentType(MediaType.APPLICATION_JSON).content(body("Clean Name", "US", "acct_frozen", 0.1)))
                .andExpect(jsonPath("$.reason").value("FREEZE"));
        mvc.perform(post("/v1/rules/evaluate").contentType(MediaType.APPLICATION_JSON).content(body("Clean Name", "US", "acct_ok", 0.1)))
                .andExpect(jsonPath("$.action").value("ALLOW"));
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(post("/v1/lists/sanctions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameNorm\":\"New Person\",\"listName\":\"LAB\",\"scoreHint\":0.5}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/v1/lists/sanctions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameNorm\":\"New Person\",\"listName\":\"LAB\",\"scoreHint\":0.5}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/v1/lists/sanctions").contentType(MediaType.APPLICATION_JSON).content("{\"nameNorm\":\"\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/v1/lists/sanctions")).andExpect(status().isOk());
        mvc.perform(get("/v1/lists/corridors")).andExpect(status().isOk());
        assertEquals(503, RulesSupport.health(() -> { throw new IllegalStateException("down"); }).getStatusCode().value());
        assertEquals("", RulesSupport.normalize(null));
    }

    private static String body(String name, String country, String account, double score) {
        return "{\"event\":{\"beneficiary\":{\"name\":\"" + name + "\",\"institution_country\":\"" + country
                + "\"},\"originator\":{\"account_id\":\"" + account + "\"}},\"sanctionsPepMaxScore\":" + score + "}";
    }
}
