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

    @Bean
    @ConditionalOnMissingBean
    public ChatModel chatModel(AiProperties properties) {
        return AiModelFactory.createChatModel(properties.toProviderConfig());
    }

    @Bean
    @ConditionalOnMissingBean
    public EmbeddingModel embeddingModel(AiProperties properties) {
        return AiModelFactory.createEmbeddingModel(properties.toProviderConfig());
    }

    @Bean
    public IncidentClassificationService incidentClassificationService(ChatModel chatModel, Validator validator) {
        return new IncidentClassificationService(chatModel, validator);
    }

    @Bean
    public TextChunker textChunker() {
        return new TextChunker();
    }

    @Bean
    public RunbookRagService runbookRagService(ChatModel chatModel, RunbookChunkRetriever retriever) {
        return new RunbookRagService(chatModel, retriever);
    }

    @Bean
    public IncidentTools incidentTools(IncidentBackendPort backendPort) {
        return new IncidentTools(backendPort);
    }

    @Bean
    public IncidentAssistantService incidentAssistantService(
            ChatModel chatModel,
            ChatMemoryStore chatMemoryStore,
            IncidentTools incidentTools
    ) {
        return new IncidentAssistantService(chatModel, chatMemoryStore, incidentTools);
    }
}
