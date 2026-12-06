package com.yitinsun.framl.apiedge;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
class EdgeForward extends OncePerRequestFilter {
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofMillis(1000))
            .build();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.startsWith("/v1/") || path.startsWith("/v1/panel/")) {
            chain.doFilter(request, response);
            return;
        }
        String query = request.getQueryString();
        String url = "http://127.0.0.1:" + port(path) + path + (query == null ? "" : "?" + query);
        int timeout = "/v1/framl/score".equals(path) ? 100 : 2000;
        String raw = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(timeout));
            if ("GET".equals(request.getMethod()) || "DELETE".equals(request.getMethod())) {
                builder.method(request.getMethod(), HttpRequest.BodyPublishers.noBody());
            } else {
                builder.header("Content-Type", "application/json");
                builder.method(request.getMethod(), HttpRequest.BodyPublishers.ofString(raw));
            }
            HttpResponse<String> upstream = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            response.setStatus(upstream.statusCode());
            response.setContentType("application/json");
            response.getWriter().write(upstream.body());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            writeDown(response, path, request.getMethod());
        } catch (Exception exception) {
            writeDown(response, path, request.getMethod());
        }
    }

    static int port(String path) {
        if (path.startsWith("/v1/framl")) {
            return 8081;
        }
        if (path.startsWith("/v1/rules") || path.startsWith("/v1/lists")) {
            return 8082;
        }
        if (path.startsWith("/v1/features")) {
            return 8083;
        }
        if (path.startsWith("/v1/scoring")) {
            return 8084;
        }
        if (path.startsWith("/v1/graph")) {
            return 8085;
        }
        if (path.startsWith("/v1/entities") || path.startsWith("/v1/onboarding") || path.startsWith("/v1/sessions")) {
            return 8086;
        }
        if (path.startsWith("/v1/pkyc")) {
            return 8087;
        }
        if (path.startsWith("/v1/cases")) {
            return 8088;
        }
        if (path.startsWith("/v1/models") || path.startsWith("/v1/audits")) {
            return 8089;
        }
        return 8081;
    }

    private static void writeDown(HttpServletResponse response, String path, String method) throws IOException {
        response.setContentType("application/json");
        if ("/v1/framl/score".equals(path) && "POST".equals(method)) {
            response.setStatus(504);
            response.getWriter().write("{\"status\":504,\"error\":\"SCORE_SLA\",\"message\":\"SCORE_SLA\",\"path\":\"/v1/framl/score\",\"fallbackAction\":\"ALLOW\"}");
            return;
        }
        response.setStatus(422);
        response.getWriter().write("{\"status\":422,\"error\":\"BUSINESS_RULE\",\"message\":\"UPSTREAM_DOWN\",\"path\":\"" + path + "\"}");
    }
}
