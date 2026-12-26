package com.incidentops.cli;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Lightweight {@link java.net.http.HttpClient} wrapper submitting CLI diagnoses as incidents
 * to {@code ops-server}.
 */
public class IncidentSubmitClient {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    /**
     * Initializes an HTTP client using the supplied Jackson {@link ObjectMapper}.
     */
    public IncidentSubmitClient(ObjectMapper objectMapper) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = objectMapper;
    }

    /**
     * Posts an incident payload to {@code POST /api/incidents} and returns the raw response body.
     */
    public String submit(String serverUrl, String reporter, String rawDescription)
            throws IOException, InterruptedException {
        String normalizedBase = serverUrl.endsWith("/")
                ? serverUrl.substring(0, serverUrl.length() - 1)
                : serverUrl;

        String payload = objectMapper.writeValueAsString(Map.of(
                "reporter", reporter,
                "source", "CLI",
                "rawDescription", rawDescription
        ));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(normalizedBase + "/api/incidents"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Server returned HTTP " + response.statusCode() + ": " + response.body());
        }
        return response.body();
    }
}
