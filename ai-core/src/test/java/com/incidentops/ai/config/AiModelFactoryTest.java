package com.incidentops.ai.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.ollama.OllamaEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiModelFactoryTest {

    @Test
    void createsDefaultOllamaModels() {
        AiProviderConfig config = AiProviderConfig.defaultOllama();

        ChatModel chatModel = AiModelFactory.createChatModel(config);
        EmbeddingModel embeddingModel = AiModelFactory.createEmbeddingModel(config);

        assertThat(chatModel).isInstanceOf(OllamaChatModel.class);
        assertThat(embeddingModel).isInstanceOf(OllamaEmbeddingModel.class);
    }

    @Test
    void createsOpenAiModelsWhenConfigured() {
        AiProviderConfig config = new AiProviderConfig(
                AiProviderConfig.Provider.OPENAI,
                null,
                "test-api-key",
                "gpt-4o-mini",
                "text-embedding-3-small",
                0.1,
                Duration.ofSeconds(30)
        );

        assertThat(AiModelFactory.createChatModel(config)).isInstanceOf(OpenAiChatModel.class);
        assertThat(AiModelFactory.createEmbeddingModel(config)).isInstanceOf(OpenAiEmbeddingModel.class);
    }

    @Test
    void rejectsOpenAiWithoutApiKey() {
        assertThatThrownBy(() -> new AiProviderConfig(
                AiProviderConfig.Provider.OPENAI,
                null,
                " ",
                null,
                null,
                0.2,
                Duration.ofSeconds(30)
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
