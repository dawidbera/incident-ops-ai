package com.incidentops.ai.agent;

import com.incidentops.ai.rag.AccessLevel;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;

import java.util.Objects;

/**
 * Coordinates the tool-calling operational assistant with session memory and confirmation guards.
 */
public class IncidentAssistantService {

    private final IncidentAssistant assistant;
    private final IncidentTools tools;

    /**
     * Builds the LangChain4j assistant service with session memory window and registered tools.
     */
    public IncidentAssistantService(
            ChatModel chatModel,
            ChatMemoryStore chatMemoryStore,
            IncidentTools tools
    ) {
        Objects.requireNonNull(chatModel, "chatModel must not be null");
        Objects.requireNonNull(chatMemoryStore, "chatMemoryStore must not be null");
        this.tools = Objects.requireNonNull(tools, "tools must not be null");

        ChatMemoryProvider memoryProvider = memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(20)
                .chatMemoryStore(chatMemoryStore)
                .build();

        this.assistant = AiServices.builder(IncidentAssistant.class)
                .chatModel(chatModel)
                .chatMemoryProvider(memoryProvider)
                .tools(tools)
                .build();
    }

    /**
     * Executes one conversational turn with role-aware runbook access and confirmation enforcement.
     */
    public AssistantReply chat(
            String sessionId,
            AccessLevel role,
            String message,
            boolean confirmedAction,
            String actor
    ) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }

        tools.beginRequest(role, confirmedAction, actor);
        try {
            String reply = assistant.chat(sessionId, message);
            IncidentTools.ToolInvocationContext ctx = tools.endRequest();
            return new AssistantReply(
                    sessionId,
                    reply,
                    ctx == null ? java.util.List.of() : ctx.toolCalls,
                    ctx == null ? null : ctx.pendingConfirmation,
                    ctx == null ? java.util.List.of() : ctx.citations
            );
        } catch (RuntimeException ex) {
            tools.endRequest();
            throw ex;
        }
    }
}
