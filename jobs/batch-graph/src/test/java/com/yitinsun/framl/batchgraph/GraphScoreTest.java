package com.yitinsun.framl.batchgraph;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphScoreTest {
    @Test
    void hopDistanceIsNegativeWhenPathExceedsFour() {
        Map<String, List<String>> edges = Map.of(
                "a", List.of("b"),
                "b", List.of("c"),
                "c", List.of("d"),
                "d", List.of("e"),
                "e", List.of("f"));
        assertEquals(-1, GraphScore.minHops(edges, Set.of("f"), "a"));
        assertEquals(2, GraphScore.minHops(edges, Set.of("c"), "a"));
        assertEquals(0.85, GraphScore.gnn(11, 4, 2), 0.0001);
    }
}
