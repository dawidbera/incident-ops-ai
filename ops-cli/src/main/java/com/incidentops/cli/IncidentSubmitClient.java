package com.incidentops.cli;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * Lightweight wrapper submitting CLI diagnoses as incidents to {@code ops-server},
 * delegating HTTP transport to {@link OpsServerClient}.
 */
public class IncidentSubmitClient {

    private final OpsServerClient serverClient;

    /**
     * Initializes an HTTP client using the supplied Jackson {@link ObjectMapper}.
     */
    public IncidentSubmitClient(ObjectMapper objectMapper) {
        this.serverClient = new OpsServerClient(objectMapper);
    }

    /**
     * Posts an incident payload to {@code POST /api/incidents} and returns the raw response body.
     */
    public String submit(String serverUrl, String reporter, String rawDescription)
            throws IOException, InterruptedException {
        return serverClient.submitIncidentRaw(serverUrl, reporter, rawDescription);
    }
}
