package com.yitinsun.framl.graphintel;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GraphTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void hopsBeyondFourAreNegative() throws Exception {
        assertEquals(-1, HopDistance.toSar(Map.of("a", List.of("b"), "b", List.of("c"), "c", List.of("d"), "d", List.of("e"), "e", List.of("f")), Set.of("f"), "a"));
        assertEquals(2, HopDistance.toSar(Map.of("a", List.of("b"), "b", List.of("c")), Set.of("c"), "a"));
        assertEquals(0, HopDistance.toSar(Map.of(), Set.of("a"), "a"));
        assertEquals(-1, HopDistance.toSar(Map.of(), Set.of(), "a"));
        jdbc.update("INSERT INTO graph_node (node_id, node_type, sar_flag) VALUES ('sar','ACCOUNT', TRUE)");
        jdbc.update("INSERT INTO graph_edge (from_id, to_id, edge_type, observed_utc) VALUES ('a','b','TRANSFERS_TO',?)", Timestamp.from(Instant.now()));
        mvc.perform(get("/v1/graph/entities/a/hops")).andExpect(status().isOk()).andExpect(jsonPath("$.minHopsToSarEntity").value(-1));
        mvc.perform(get("/v1/graph/entities/a/neighborhood")).andExpect(status().isOk());
        mvc.perform(get("/v1/graph/rings")).andExpect(status().isOk());
        mvc.perform(get("/health")).andExpect(status().isOk());
    }
}
