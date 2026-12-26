package com.incidentops.server.config;

import com.incidentops.ai.agent.IncidentAssistantService;
import com.incidentops.ai.agent.IncidentBackendPort;
import com.incidentops.ai.agent.IncidentTools;
import com.incidentops.ai.classification.IncidentClassificationService;
import com.incidentops.ai.config.AiModelFactory;
import com.incidentops.ai.rag.RunbookChunkRetriever;
import com.incidentops.ai.rag.RunbookRagService;
import com.incidentops.ai.rag.TextChunker;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import jakarta.validation.Validator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires LangChain4j models and {@code ai-core} services into the Spring application context.
 */
@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfiguration {

    /**
     * Registers the default {@link ChatModel} bean when no test override is present.
     */
    @Bean
    @ConditionalOnMissingBean
    public ChatModel chatModel(AiProperties properties) {
        return AiModelFactory.createChatModel(properties.toProviderConfig());
    }

    /**
     * Registers the default {@link EmbeddingModel} bean when no test override is present.
     */
    @Bean
    @ConditionalOnMissingBean
    public EmbeddingModel embeddingModel(AiProperties properties) {
        return AiModelFactory.createEmbeddingModel(properties.toProviderConfig());
    }

    /**
     * Creates the structured incident classification service backed by Bean Validation.
     */
    @Bean
    public IncidentClassificationService incidentClassificationService(ChatModel chatModel, Validator validator) {
        return new IncidentClassificationService(chatModel, validator);
    }

    /**
     * Creates the deterministic markdown/text chunker used for runbook ingestion.
     */
    @Bean
    public TextChunker textChunker() {
        return new TextChunker();
    }

    /**
     * Creates the RBAC-aware runbook RAG synthesis service.
     */
    @Bean
    public RunbookRagService runbookRagService(ChatModel chatModel, RunbookChunkRetriever retriever) {
        return new RunbookRagService(chatModel, retriever);
    }

    /**
     * Registers LangChain4j {@code @Tool} bindings backed by {@link IncidentBackendPort}.
     */
    @Bean
    public IncidentTools incidentTools(IncidentBackendPort backendPort) {
        return new IncidentTools(backendPort);
    }

    /**
     * Creates the conversational assistant service with persistent session memory.
     */
    @Bean
    public IncidentAssistantService incidentAssistantService(
            ChatModel chatModel,
            ChatMemoryStore chatMemoryStore,
            IncidentTools incidentTools
    ) {
        return new IncidentAssistantService(chatModel, chatMemoryStore, incidentTools);
    }
}
