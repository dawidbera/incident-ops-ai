package com.incidentops.server.incident.dto;

import com.incidentops.server.incident.IncidentStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Response returned immediately upon accepting an incident for async classification.
 */
public record CreateIncidentResponse(
        UUID id,
        IncidentStatus status,
        Instant createdAt
) {
}
