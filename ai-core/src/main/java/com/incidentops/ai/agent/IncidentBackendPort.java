package com.incidentops.ai.agent;

import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RunbookCitation;

import java.util.List;
import java.util.UUID;

/**
 * Backend port exposed to {@link IncidentTools} without coupling {@code ai-core} to Spring/JPA.
 */
public interface IncidentBackendPort {

    List<IncidentSummaryView> findSimilarIncidents(String query, int limit);

    List<IncidentSummaryView> listRecentIncidents(String serviceName, int limit);

    IncidentSummaryView getIncidentDetails(UUID incidentId);

    ServiceHealthView getServiceStatus(String serviceName);

    List<RunbookCitation> searchRunbooks(String query, String serviceName, AccessLevel role, int limit);

    EscalationResultView escalateIncident(UUID incidentId, String targetTeam, String reason, String confirmedBy);

    /**
     * Compact incident view returned to the LLM tool layer.
     */
    record IncidentSummaryView(
            UUID id,
            String status,
            String category,
            String severity,
            String affectedService,
            String summary
    ) {
    }

    /**
     * Aggregated service health status derived from recent incidents.
     */
    record ServiceHealthView(
            String serviceName,
            String healthStatus,
            long openHighOrCriticalCount,
            long totalRecentCount
    ) {
    }

    /**
     * Result returned after persisting a confirmed escalation.
     */
    record EscalationResultView(
            UUID escalationId,
            UUID incidentId,
            String targetTeam,
            String status
    ) {
    }
}
