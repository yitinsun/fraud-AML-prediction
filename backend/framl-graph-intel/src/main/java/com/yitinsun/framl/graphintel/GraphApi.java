package com.yitinsun.framl.graphintel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@SpringBootApplication
class FramlGraphIntelApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlGraphIntelApplication.class, args);
    }
}

@RestController
class GraphApi {
    private final JdbcTemplate jdbc;

    GraphApi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/health")
    ResponseEntity<Map<String, String>> health() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("status", "UP"));
        } catch (RuntimeException exception) {
            return ResponseEntity.status(503).body(Map.of("status", "DOWN"));
        }
    }

    @GetMapping("/v1/graph/entities/{entityId}/neighborhood")
    Map<String, Object> neighborhood(@PathVariable String entityId) {
        List<Map<String, Object>> nodes = jdbc.queryForList(
                "SELECT to_id AS node_id, edge_type AS node_type FROM graph_edge WHERE from_id = ?", entityId);
        return Map.of("nodes", nodes);
    }

    @GetMapping("/v1/graph/entities/{entityId}/hops")
    Map<String, Object> hops(@PathVariable String entityId) {
        return Map.of("minHopsToSarEntity", HopDistance.toSar(edges(), sar(), entityId));
    }

    @GetMapping("/v1/graph/rings")
    Map<String, Object> rings() {
        return Map.of("items", jdbc.queryForList(
                "SELECT from_id AS entity_id, COUNT(*) AS fan_out FROM graph_edge GROUP BY from_id"));
    }

    private Map<String, List<String>> edges() {
        Map<String, List<String>> map = new HashMap<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT from_id, to_id FROM graph_edge")) {
            String from = String.valueOf(row.getOrDefault("FROM_ID", row.get("from_id")));
            String to = String.valueOf(row.getOrDefault("TO_ID", row.get("to_id")));
            map.computeIfAbsent(from, key -> new java.util.ArrayList<>()).add(to);
        }
        return map;
    }

    private Set<String> sar() {
        Set<String> ids = new HashSet<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT node_id FROM graph_node WHERE sar_flag = TRUE")) {
            ids.add(String.valueOf(row.getOrDefault("NODE_ID", row.get("node_id"))));
        }
        return ids;
    }
}

final class HopDistance {
    private HopDistance() {
    }

    static int toSar(Map<String, List<String>> edges, Set<String> sar, String start) {
        if (sar.contains(start)) {
            return 0;
        }
        ArrayDeque<String> queue = new ArrayDeque<>();
        Map<String, Integer> dist = new HashMap<>();
        queue.add(start);
        dist.put(start, 0);
        while (!queue.isEmpty()) {
            String current = queue.remove();
            int next = dist.get(current) + 1;
            if (next > 4) {
                return -1;
            }
            for (String neighbor : edges.getOrDefault(current, List.of())) {
                if (dist.containsKey(neighbor)) {
                    continue;
                }
                if (sar.contains(neighbor)) {
                    return next;
                }
                dist.put(neighbor, next);
                queue.add(neighbor);
            }
        }
        return -1;
    }
}
