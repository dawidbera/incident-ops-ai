package com.incidentops.ai.agent;

import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RunbookCitation;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Safe Java {@code @Tool} methods exposed to the operational agent.
 *
 * <p>Read-only queries run immediately; state-changing escalation is guarded by a server-side
 * confirmation flag so prompt injection or autonomous model guesses cannot mutate data unconfirmed.
 */
public class IncidentTools {

    private final IncidentBackendPort backend;
    private final ThreadLocal<ToolInvocationContext> contextHolder = new ThreadLocal<>();

    public IncidentTools(IncidentBackendPort backend) {
        this.backend = Objects.requireNonNull(backend, "backend must not be null");
    }

    void beginRequest(AccessLevel role, boolean confirmedAction, String actor) {
        contextHolder.set(new ToolInvocationContext(
                role == null ? AccessLevel.PUBLIC : role,
                confirmedAction,
                actor == null || actor.isBlank() ? "operator" : actor
        ));
    }

    ToolInvocationContext endRequest() {
        ToolInvocationContext ctx = contextHolder.get();
        contextHolder.remove();
        return ctx;
    }

    @Tool("Find historically similar classified incidents using semantic search")
    public List<IncidentBackendPort.IncidentSummaryView> findSimilarIncidents(
            @P("Symptom or error description to search for") String query,
            @P("Maximum number of results, between 1 and 10") int limit
    ) {
        recordToolCall("findSimilarIncidents");
        int bounded = Math.max(1, Math.min(limit <= 0 ? 5 : limit, 10));
        return backend.findSimilarIncidents(query, bounded);
    }

    @Tool("List recent incidents, optionally filtered by affected service name")
    public List<IncidentBackendPort.IncidentSummaryView> listRecentIncidents(
            @P("Optional service name filter, or empty string for all services") String serviceName,
            @P("Maximum number of incidents to return, between 1 and 10") int limit
    ) {
        recordToolCall("listRecentIncidents");
        int bounded = Math.max(1, Math.min(limit <= 0 ? 5 : limit, 10));
        return backend.listRecentIncidents(serviceName, bounded);
    }

    @Tool("Fetch details of a specific incident by UUID")
    public IncidentBackendPort.IncidentSummaryView getIncidentDetails(
            @P("Incident UUID string") String incidentId
    ) {
        recordToolCall("getIncidentDetails");
        UUID uuid = UUID.fromString(incidentId.trim());
        return backend.getIncidentDetails(uuid);
    }

    @Tool("Check aggregated health status for a service based on recent incidents")
    public IncidentBackendPort.ServiceHealthView getServiceStatus(
            @P("Service name, e.g. orders-service") String serviceName
    ) {
        recordToolCall("getServiceStatus");
        return backend.getServiceStatus(serviceName);
    }

    @Tool("Search indexed operational runbooks allowed for the caller's role")
    public List<RunbookCitation> searchRunbooks(
            @P("Technical question or error keywords") String query,
            @P("Optional service name filter, or empty string") String serviceName
    ) {
        recordToolCall("searchRunbooks");
        ToolInvocationContext ctx = currentContext();
        List<RunbookCitation> citations = backend.searchRunbooks(query, serviceName, ctx.role, 4);
        ctx.citations.addAll(citations);
        return citations;
    }

    @Tool("Escalate an incident to an on-call team; requires explicit user confirmation")
    public String escalateIncident(
            @P("Incident UUID string") String incidentId,
            @P("Target team name, e.g. dba-oncall") String targetTeam,
            @P("Short justification for the escalation") String reason
    ) {
        recordToolCall("escalateIncident");
        UUID uuid = UUID.fromString(incidentId.trim());
        ToolInvocationContext ctx = currentContext();

        if (!ctx.confirmedAction) {
            ctx.pendingConfirmation = new PendingConfirmation(
                    "ESCALATE_INCIDENT",
                    uuid,
                    targetTeam,
                    reason
            );
            return "CONFIRMATION_REQUIRED: Escalating incident " + uuid + " to " + targetTeam
                    + " was NOT executed because explicit user confirmation is required.";
        }

        IncidentBackendPort.EscalationResultView result =
                backend.escalateIncident(uuid, targetTeam, reason, ctx.actor);
        return "ESCALATED: Incident " + result.incidentId() + " escalated to "
                + result.targetTeam() + " (escalationId=" + result.escalationId() + ").";
    }

    private void recordToolCall(String name) {
        ToolInvocationContext ctx = contextHolder.get();
        if (ctx != null) {
            ctx.toolCalls.add(name);
        }
    }

    private ToolInvocationContext currentContext() {
        ToolInvocationContext ctx = contextHolder.get();
        if (ctx == null) {
            return new ToolInvocationContext(AccessLevel.PUBLIC, false, "operator");
        }
        return ctx;
    }

    static final class ToolInvocationContext {
        final AccessLevel role;
        final boolean confirmedAction;
        final String actor;
        final List<String> toolCalls = new ArrayList<>();
        final List<RunbookCitation> citations = new ArrayList<>();
        PendingConfirmation pendingConfirmation;

        ToolInvocationContext(AccessLevel role, boolean confirmedAction, String actor) {
            this.role = role;
            this.confirmedAction = confirmedAction;
            this.actor = actor;
        }
    }
}
