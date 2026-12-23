package com.incidentops.server.incident.dto;

import com.incidentops.server.incident.IncidentSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code POST /api/incidents}.
 */
public record CreateIncidentRequest(
        @NotBlank(message = "reporter must not be blank")
        @Size(max = 255, message = "reporter must not exceed 255 characters")
        String reporter,

        IncidentSource source,

        @NotBlank(message = "rawDescription must not be blank")
        @Size(max = 20000, message = "rawDescription must not exceed 20000 characters")
        String rawDescription
) {
}
