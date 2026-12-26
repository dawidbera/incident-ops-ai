package com.incidentops.server.agent;

import com.incidentops.ai.agent.AssistantReply;
import com.incidentops.ai.agent.IncidentAssistantService;
import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.server.agent.dto.AssistantChatRequest;
import com.incidentops.server.config.AiMetrics;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoint for interacting with the tool-calling operational assistant.
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final IncidentAssistantService assistantService;
    private final AiMetrics aiMetrics;

    /**
     * Creates the assistant REST controller.
     */
    public AssistantController(IncidentAssistantService assistantService, AiMetrics aiMetrics) {
        this.assistantService = assistantService;
        this.aiMetrics = aiMetrics;
    }

    /**
     * Processes one assistant chat turn and records metrics; defaults role to {@code PUBLIC}.
     */
    @PostMapping("/chat")
    public AssistantReply chat(@Valid @RequestBody AssistantChatRequest request) {
        AccessLevel effectiveRole = request.role() == null ? AccessLevel.PUBLIC : request.role();
        aiMetrics.incrementAssistantTurn();
        return aiMetrics.recordLlmOperation(
                "assistant_chat",
                () -> assistantService.chat(
                        request.sessionId(),
                        effectiveRole,
                        request.message(),
                        request.confirmedAction(),
                        request.actor()
                )
        );
    }
}
