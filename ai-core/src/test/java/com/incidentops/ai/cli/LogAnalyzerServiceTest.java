package com.incidentops.ai.cli;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LogAnalyzerServiceTest {

    @Test
    void extractsStackTraceAndReturnsValidatedDiagnosis() {
        String noisyLog = """
                2026-12-22 10:00:00 INFO  Startup complete
                2026-12-22 10:00:01 INFO  Loaded config
                2026-12-22 10:00:02 DEBUG Heartbeat ok
                2026-12-22 10:00:03 DEBUG Cache warmup
                2026-12-22 10:00:05 ERROR OrderController - Failed to save order
                java.sql.SQLTransientConnectionException: HikariPool-1 - Connection is not available
                    at com.zaxxer.hikari.pool.HikariPool.createTimeoutException(HikariPool.java:696)
                    at com.incidentops.orders.OrderRepository.save(OrderRepository.java:42)
                2026-12-22 10:00:09 INFO  Health check passed
                """;

        String extracted = LogExtractor.extractRelevantSnippet(noisyLog);
        assertThat(extracted).contains("SQLTransientConnectionException");
        assertThat(extracted).contains("OrderRepository.save");
        assertThat(extracted).doesNotContain("Startup complete");

        ChatModel stubModel = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                return ChatResponse.builder()
                        .aiMessage(AiMessage.from("""
                                {
                                  "rootCause": "HikariCP connection pool exhausted while saving order.",
                                  "suspectedClass": "com.incidentops.orders.OrderRepository",
                                  "suggestedFix": "Shorten transaction scope and verify maximum-pool-size.",
                                  "suggestedJunitTest": "@Test void failsGracefullyOnPoolTimeout() { ... }"
                                }
                                """))
                        .build();
            }
        };

        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        LogAnalyzerService service = new LogAnalyzerService(stubModel, validator);
        LogDiagnosis diagnosis = service.analyzeLog(noisyLog, "orders-service");

        assertThat(diagnosis.suspectedClass()).contains("OrderRepository");
        assertThat(diagnosis.rootCause()).contains("HikariCP");
    }

    @Test
    void rejectsBlankLog() {
        ChatModel stubModel = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                return ChatResponse.builder().aiMessage(AiMessage.from("{}")).build();
            }
        };
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        LogAnalyzerService service = new LogAnalyzerService(stubModel, validator);

        assertThatThrownBy(() -> service.analyzeLog("   \n ", "orders-service"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
