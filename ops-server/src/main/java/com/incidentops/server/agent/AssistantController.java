package com.incidentops.server.agent;

import com.incidentops.ai.agent.AssistantReply;
import com.incidentops.ai.agent.IncidentAssistantService;
import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.server.agent.dto.AssistantChatRequest;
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

    public AssistantController(IncidentAssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/chat")
    public AssistantReply chat(@Valid @RequestBody AssistantChatRequest request) {
        AccessLevel effectiveRole = request.role() == null ? AccessLevel.PUBLIC : request.role();
        return assistantService.chat(
                request.sessionId(),
                effectiveRole,
                request.message(),
                request.confirmedAction(),
                request.actor()
        );
    }
}
