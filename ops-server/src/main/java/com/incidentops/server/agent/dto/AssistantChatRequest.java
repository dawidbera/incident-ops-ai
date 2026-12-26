package com.incidentops.server.agent.dto;

import com.incidentops.ai.rag.AccessLevel;
import jakarta.validation.constraints.NotBlank;

/**
 * Request body for {@code POST /api/assistant/chat}.
 */
public record AssistantChatRequest(
        @NotBlank(message = "sessionId must not be blank")
        String sessionId,

        AccessLevel role,

        @NotBlank(message = "message must not be blank")
        String message,

        boolean confirmedAction,

        String actor
) {
}
