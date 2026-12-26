package com.incidentops.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentops.ai.rag.AccessLevel;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Shared HTTP client for {@code ops-cli} commands communicating with {@code ops-server} REST endpoints.
 */
public class OpsServerClient {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    /**
     * Creates an HTTP client configured with a default connect timeout and the supplied Jackson mapper.
     */
    public OpsServerClient(ObjectMapper objectMapper) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = objectMapper;
    }

    /**
     * Submits a raw incident to {@code POST /api/incidents} and returns the raw JSON response string.
     */
    public String submitIncidentRaw(String serverUrl, String reporter, String rawDescription)
            throws IOException, InterruptedException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reporter", reporter);
        body.put("source", "CLI");
        body.put("rawDescription", rawDescription);
        return sendRaw(serverUrl, "/api/incidents", "POST", body, Duration.ofSeconds(15));
    }

    /**
     * Submits a raw incident to {@code POST /api/incidents} and returns the parsed JSON response.
     */
    public JsonNode submitIncident(String serverUrl, String reporter, String rawDescription)
            throws IOException, InterruptedException {
        return objectMapper.readTree(submitIncidentRaw(serverUrl, reporter, rawDescription));
    }

    /**
     * Retrieves a single incident via {@code GET /api/incidents/{id}}.
     */
    public JsonNode getIncident(String serverUrl, String incidentId)
            throws IOException, InterruptedException {
        String encodedId = URLEncoder.encode(incidentId.trim(), StandardCharsets.UTF_8);
        return sendJson(serverUrl, "/api/incidents/" + encodedId, "GET", null, Duration.ofSeconds(15));
    }

    /**
     * Lists incidents via {@code GET /api/incidents} with optional status, severity, and service filters.
     */
    public JsonNode listIncidents(String serverUrl, String status, String severity, String service)
            throws IOException, InterruptedException {
        StringJoiner query = new StringJoiner("&");
        appendQueryParam(query, "status", status);
        appendQueryParam(query, "severity", severity);
        appendQueryParam(query, "service", service);
        String path = query.length() == 0 ? "/api/incidents" : "/api/incidents?" + query;
        return sendJson(serverUrl, path, "GET", null, Duration.ofSeconds(15));
    }

    /**
     * Queries indexed runbooks via {@code POST /api/rag/query}.
     */
    public JsonNode queryRag(
            String serverUrl,
            String question,
            String serviceName,
            AccessLevel role,
            Integer topK
    ) throws IOException, InterruptedException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("question", question);
        if (serviceName != null && !serviceName.isBlank()) {
            body.put("serviceName", serviceName.trim());
        }
        if (role != null) {
            body.put("role", role.name());
        }
        if (topK != null) {
            body.put("topK", topK);
        }
        return sendJson(serverUrl, "/api/rag/query", "POST", body, Duration.ofSeconds(90));
    }

    /**
     * Sends a chat turn to the operational assistant via {@code POST /api/assistant/chat}.
     */
    public JsonNode chat(
            String serverUrl,
            String sessionId,
            AccessLevel role,
            String message,
            boolean confirmedAction,
            String actor
    ) throws IOException, InterruptedException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sessionId", sessionId);
        if (role != null) {
            body.put("role", role.name());
        }
        body.put("message", message);
        body.put("confirmedAction", confirmedAction);
        if (actor != null && !actor.isBlank()) {
            body.put("actor", actor.trim());
        }
        return sendJson(serverUrl, "/api/assistant/chat", "POST", body, Duration.ofSeconds(90));
    }

    /**
     * Executes an HTTP request and parses the JSON response into a {@link JsonNode}.
     */
    private JsonNode sendJson(
            String serverUrl,
            String path,
            String method,
            Object bodyPayload,
            Duration timeout
    ) throws IOException, InterruptedException {
        String responseBody = sendRaw(serverUrl, path, method, bodyPayload, timeout);
        return objectMapper.readTree(responseBody);
    }

    /**
     * Executes an HTTP request against {@code ops-server} and surfaces RFC 7807 error details on failure.
     */
    private String sendRaw(
            String serverUrl,
            String path,
            String method,
            Object bodyPayload,
            Duration timeout
    ) throws IOException, InterruptedException {
        String normalizedBase = serverUrl.endsWith("/")
                ? serverUrl.substring(0, serverUrl.length() - 1)
                : serverUrl;

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(normalizedBase + path))
                .timeout(timeout)
                .header("Accept", "application/json");

        if ("POST".equals(method)) {
            String json = objectMapper.writeValueAsString(bodyPayload);
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json));
        } else {
            builder.GET();
        }

        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException(formatHttpError(response.statusCode(), response.body()));
        }
        return response.body();
    }

    /**
     * Formats non-2xx responses concisely, extracting RFC 7807 {@code title} and {@code detail} when present.
     */
    private String formatHttpError(int statusCode, String body) {
        if (body != null && !body.isBlank()) {
            try {
                JsonNode node = objectMapper.readTree(body);
                String title = node.path("title").asText("");
                String detail = node.path("detail").asText("");
                if (!detail.isBlank()) {
                    return title.isBlank()
                            ? "Server returned HTTP " + statusCode + ": " + detail
                            : "Server returned HTTP " + statusCode + " (" + title + "): " + detail;
                }
            } catch (IOException ignored) {
                // Fall back to raw body below when error payload is not JSON.
            }
        }
        return "Server returned HTTP " + statusCode + ": " + body;
    }

    /**
     * Appends a URL-encoded query parameter when its value is non-blank.
     */
    private static void appendQueryParam(StringJoiner joiner, String name, String value) {
        if (value != null && !value.isBlank()) {
            joiner.add(name + "=" + URLEncoder.encode(value.trim(), StandardCharsets.UTF_8));
        }
    }
}
