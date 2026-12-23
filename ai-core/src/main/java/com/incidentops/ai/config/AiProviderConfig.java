package com.incidentops.ai.config;

import java.time.Duration;

/**
 * Configuration record controlling LLM chat and embedding provider selection.
 *
 * <p>Defaults to local Ollama with lightweight CPU-friendly models ({@code qwen2.5:3b} and
 * {@code all-minilm}) while allowing seamless switching to external OpenAI-compatible APIs.
 */
public record AiProviderConfig(
        Provider provider,
        String baseUrl,
        String apiKey,
        String chatModelName,
        String embeddingModelName,
        double temperature,
        Duration timeout
) {

    /**
     * Supported LLM providers.
     */
    public enum Provider {
        OLLAMA,
        OPENAI
    }

    /**
     * Validates configuration fields and normalizes null defaults where safe.
     */
    public AiProviderConfig {
        if (provider == null) {
            provider = Provider.OLLAMA;
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = provider == Provider.OLLAMA
                    ? "http://localhost:11434"
                    : "https://api.openai.com/v1";
        }
        if (chatModelName == null || chatModelName.isBlank()) {
            chatModelName = provider == Provider.OLLAMA ? "qwen2.5:3b" : "gpt-4o-mini";
        }
        if (embeddingModelName == null || embeddingModelName.isBlank()) {
            embeddingModelName = provider == Provider.OLLAMA ? "all-minilm" : "text-embedding-3-small";
        }
        if (temperature < 0.0 || temperature > 2.0) {
            throw new IllegalArgumentException("temperature must be between 0.0 and 2.0");
        }
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            timeout = Duration.ofSeconds(90);
        }
        if (provider == Provider.OPENAI && (apiKey == null || apiKey.isBlank())) {
            throw new IllegalArgumentException("apiKey is required when provider is OPENAI");
        }
    }

    /**
     * Returns default Ollama configuration suited for local CPU-only development hosts.
     */
    public static AiProviderConfig defaultOllama() {
        return new AiProviderConfig(
                Provider.OLLAMA,
                "http://localhost:11434",
                null,
                "qwen2.5:3b",
                "all-minilm",
                0.2,
                Duration.ofSeconds(90)
        );
    }
}
