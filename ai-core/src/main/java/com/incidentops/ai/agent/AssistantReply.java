package com.incidentops.ai.agent;

import com.incidentops.ai.rag.RunbookCitation;

import java.util.List;

/**
 * Structured response returned by {@link IncidentAssistantService}.
 */
public record AssistantReply(
        String sessionId,
        String reply,
        List<String> toolCalls,
        PendingConfirmation pendingConfirmation,
        List<RunbookCitation> citations
) {
    public AssistantReply {
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        citations = citations == null ? List.of() : List.copyOf(citations);
    }
}
