package com.yitinsun.framl.apiedge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SpringBootApplication
class FramlApiEdgeApplication {
    public static void main(String[] args) {
        SpringApplication.run(FramlApiEdgeApplication.class, args);
    }
}

@RestController
class EdgeApi {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofMillis(300))
            .build();

    EdgeApi(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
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

    @GetMapping("/v1/panel/command-center")
    Map<String, Object> command() {
        return EdgeViews.commandFrom(
                fetch("http://127.0.0.1:8081/v1/framl/decisions?limit=200"),
                fetch("http://127.0.0.1:8088/v1/cases"),
                fetch("http://127.0.0.1:8087/v1/pkyc/queue"));
    }

    private JsonNode fetch(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(300)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                return null;
            }
            return mapper.readTree(response.body());
        } catch (Exception exception) {
            return null;
        }
    }

    @GetMapping("/v1/panel/pipeline-health")
    Map<String, Object> pipeline() {
        String mysql = "UP";
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
        } catch (RuntimeException exception) {
            mysql = "DOWN";
        }
        return EdgeViews.pipeline(mysql, probe(9092), probe(8091), probe(8092));
    }

    @GetMapping("/v1/panel/latency-budget")
    Map<String, Object> latency() {
        return EdgeViews.latency();
    }

    private static String probe(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 300);
            return "UP";
        } catch (Exception exception) {
            return "DOWN";
        }
    }
}

final class EdgeViews {
    private EdgeViews() {
    }

    static Map<String, Object> commandFrom(JsonNode decisions, JsonNode cases, JsonNode queue) {
        int allow = 0;
        int step = 0;
        int hold = 0;
        int block = 0;
        List<JsonNode> items = new ArrayList<>();
        if (decisions != null) {
            decisions.path("items").forEach(items::add);
            for (JsonNode item : items) {
                switch (item.path("action").asText()) {
                    case "ALLOW" -> allow++;
                    case "STEP_UP_AUTH" -> step++;
                    case "HOLD_AND_CHALLENGE" -> hold++;
                    case "BLOCK" -> block++;
                    default -> {
                    }
                }
            }
        }
        int open = 0;
        if (cases != null) {
            for (JsonNode item : cases.path("items")) {
                String status = item.path("status").asText(item.path("STATUS").asText(""));
                if ("OPEN".equals(status)) {
                    open++;
                }
            }
        }
        int depth = queue == null ? 0 : queue.path("items").size();
        Map<String, Object> body = command("framl-ensemble-v4.2.1", allow, step, hold, block, open, depth);
        List<Map<String, Object>> recent = new ArrayList<>();
        int start = Math.max(0, items.size() - 10);
        for (int i = items.size() - 1; i >= start; i--) {
            JsonNode item = items.get(i);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("txId", item.path("txId").asText());
            row.put("action", item.path("action").asText());
            row.put("dispositionCode", item.path("dispositionCode").asText());
            row.put("latencyMs", item.path("latencyMs").asDouble());
            row.put("modelVersion", item.path("modelVersion").asText());
            recent.add(row);
        }
        body.put("recentDecisions", recent);
        return body;
    }

    static Map<String, Object> command(String champion, int allow, int step, int hold, int block, int cases, int queue) {
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("ALLOW", allow);
        counts.put("STEP_UP_AUTH", step);
        counts.put("HOLD_AND_CHALLENGE", hold);
        counts.put("BLOCK", block);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("championVersion", champion);
        body.put("decisionCounts", counts);
        body.put("openCases", cases);
        body.put("pkycQueueDepth", queue);
        body.put("recentDecisions", List.of());
        return body;
    }

    static Map<String, Object> pipeline(String mysql, String kafka, String flink, String spark) {
        int[] ports = {8080, 8081, 8082, 8083, 8084, 8085, 8086, 8087, 8088, 8089};
        String[] ids = {"api-edge", "payment-gateway", "rules-guardrail", "feature-store", "scoring",
                "graph-intel", "entity-resolution", "pkyc-risk", "case-investigation", "model-governance"};
        List<Map<String, Object>> services = new ArrayList<>();
        for (int i = 0; i < ids.length; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", ids[i]);
            row.put("port", ports[i]);
            row.put("status", probeQuiet(ports[i]));
            services.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("mysql", mysql);
        body.put("kafka", kafka);
        body.put("flink", flink);
        body.put("spark", spark);
        body.put("services", services);
        return body;
    }

    static Map<String, Object> latency() {
        List<Map<String, Object>> stages = List.of(
                Map.of("name", "rules", "budgetMs", 5),
                Map.of("name", "features", "budgetMs", 10),
                Map.of("name", "scoring", "budgetMs", 17),
                Map.of("name", "policy", "budgetMs", 8),
                Map.of("name", "publish", "budgetMs", 35));
        return Map.of("totalMs", 75, "stages", stages);
    }

    private static String probeQuiet(int port) {
        try (java.net.Socket socket = new java.net.Socket()) {
            socket.connect(new java.net.InetSocketAddress("127.0.0.1", port), 300);
            return "UP";
        } catch (Exception exception) {
            return "DOWN";
        }
    }
}
