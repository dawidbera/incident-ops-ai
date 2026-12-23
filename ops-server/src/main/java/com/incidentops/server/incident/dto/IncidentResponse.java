package com.incidentops.server.incident.dto;

import com.incidentops.ai.classification.IncidentCategory;
import com.incidentops.ai.classification.IncidentSeverity;
import com.incidentops.server.incident.IncidentEntity;
import com.incidentops.server.incident.IncidentSource;
import com.incidentops.server.incident.IncidentStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Full incident representation returned by {@code GET /api/incidents} endpoints.
 */
public record IncidentResponse(
        UUID id,
        IncidentStatus status,
        String reporter,
        IncidentSource source,
        String rawDescription,
        ClassificationPayload classification,
        Instant createdAt,
        Instant updatedAt
) {

    /**
     * Structured classification view nested inside {@link IncidentResponse}.
     */
    public record ClassificationPayload(
            IncidentCategory category,
            IncidentSeverity severity,
            String affectedService,
            String summary,
            List<String> suggestedTags
    ) {
    }

    /**
     * Maps a persisted {@link IncidentEntity} into an API response record.
     */
    public static IncidentResponse from(IncidentEntity entity) {
        ClassificationPayload classification = entity.getCategory() == null ? null : new ClassificationPayload(
                entity.getCategory(),
                entity.getSeverity(),
                entity.getAffectedService(),
                entity.getSummary(),
                entity.getSuggestedTags() == null ? List.of() : entity.getSuggestedTags()
        );
        return new IncidentResponse(
                entity.getId(),
                entity.getStatus(),
                entity.getReporter(),
                entity.getSource(),
                entity.getRawDescription(),
                classification,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
