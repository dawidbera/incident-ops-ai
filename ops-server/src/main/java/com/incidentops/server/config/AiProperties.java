package com.incidentops.server.config;

import com.incidentops.ai.config.AiProviderConfig;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Spring configuration properties mapping {@code incidentops.ai.*} to {@link AiProviderConfig}.
 */
@ConfigurationProperties(prefix = "incidentops.ai")
public record AiProperties(
        AiProviderConfig.Provider provider,
        String baseUrl,
        String apiKey,
        String chatModel,
        String embeddingModel,
        double temperature,
        long timeoutSeconds
) {
    /**
     * Converts Spring properties into a framework-agnostic {@link AiProviderConfig}.
     */
    public AiProviderConfig toProviderConfig() {
        long effectiveTimeout = timeoutSeconds > 0 ? timeoutSeconds : 90;
        return new AiProviderConfig(
                provider,
                baseUrl,
                apiKey,
                chatModel,
                embeddingModel,
                temperature,
                Duration.ofSeconds(effectiveTimeout)
        );
    }
}
