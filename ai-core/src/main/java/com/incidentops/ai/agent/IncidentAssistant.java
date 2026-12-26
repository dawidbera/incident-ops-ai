package com.incidentops.ai.agent;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;

/**
 * LangChain4j declarative AI service for the operational incident assistant.
 */
public interface IncidentAssistant {

    /**
     * Executes one conversational turn within the given session memory and tool environment.
     *
     * @param sessionId stable session identifier used to load/save conversation memory
     * @param message   operator prompt or follow-up question
     * @return assistant response grounded in tool outputs
     */
    @SystemMessage("""
            You are IncidentOps AI, a disciplined SRE operational assistant.
            Use the provided Java tools to inspect incidents, service health, or runbooks instead of guessing.
            Never invent incident UUIDs or claim an escalation succeeded unless escalateIncident returned ESCALATED.
            If escalateIncident returns CONFIRMATION_REQUIRED, explain clearly that confirmation is required before proceeding.
            """)
    String chat(@MemoryId String sessionId, @UserMessage String message);
}
