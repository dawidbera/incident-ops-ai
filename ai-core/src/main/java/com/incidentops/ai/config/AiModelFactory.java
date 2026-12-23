package com.incidentops.ai.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.ollama.OllamaEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;

import java.util.Objects;

/**
 * Factory creating LangChain4j {@link ChatModel} and {@link EmbeddingModel} instances
 * from {@link AiProviderConfig} without coupling callers to Spring.
 */
public final class AiModelFactory {

    private AiModelFactory() {
    }

    /**
     * Builds a {@link ChatModel} configured for the selected provider.
     *
     * @param config provider configuration (must not be null)
     * @return configured chat model instance
     */
    public static ChatModel createChatModel(AiProviderConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        return switch (config.provider()) {
            case OLLAMA -> OllamaChatModel.builder()
                    .baseUrl(config.baseUrl())
                    .modelName(config.chatModelName())
                    .temperature(config.temperature())
                    .timeout(config.timeout())
                    .build();
            case OPENAI -> OpenAiChatModel.builder()
                    .baseUrl(config.baseUrl())
                    .apiKey(config.apiKey())
                    .modelName(config.chatModelName())
                    .temperature(config.temperature())
                    .timeout(config.timeout())
                    .build();
        };
    }

    /**
     * Builds an {@link EmbeddingModel} configured for the selected provider.
     *
     * @param config provider configuration (must not be null)
     * @return configured embedding model instance
     */
    public static EmbeddingModel createEmbeddingModel(AiProviderConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        return switch (config.provider()) {
            case OLLAMA -> OllamaEmbeddingModel.builder()
                    .baseUrl(config.baseUrl())
                    .modelName(config.embeddingModelName())
                    .timeout(config.timeout())
                    .build();
            case OPENAI -> OpenAiEmbeddingModel.builder()
                    .baseUrl(config.baseUrl())
                    .apiKey(config.apiKey())
                    .modelName(config.embeddingModelName())
                    .timeout(config.timeout())
                    .build();
        };
    }
}
