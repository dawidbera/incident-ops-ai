package com.incidentops.ai.agent;

import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RunbookCitation;

import java.util.List;
import java.util.UUID;

/**
 * Backend port exposed to {@link IncidentTools} without coupling {@code ai-core} to Spring/JPA.
 */
public interface IncidentBackendPort {

    /**
     * Returns up to {@code limit} classified incidents semantically closest to {@code query}.
     */
    List<IncidentSummaryView> findSimilarIncidents(String query, int limit);

    /**
     * Lists recent incidents ordered newest-first, optionally filtered by {@code serviceName}.
     */
    List<IncidentSummaryView> listRecentIncidents(String serviceName, int limit);

    /**
     * Fetches summary details for a single incident by UUID.
     */
    IncidentSummaryView getIncidentDetails(UUID incidentId);

    /**
     * Computes aggregated health status for {@code serviceName} from stored incidents.
     */
    ServiceHealthView getServiceStatus(String serviceName);

    /**
     * Searches indexed runbooks visible to {@code role}, optionally filtered by {@code serviceName}.
     */
    List<RunbookCitation> searchRunbooks(String query, String serviceName, AccessLevel role, int limit);

    /**
     * Persists a confirmed escalation for {@code incidentId} and marks it escalated.
     */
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
