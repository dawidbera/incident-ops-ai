package com.incidentops.ai.classification;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IncidentClassificationServiceTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void classifiesValidStructuredJsonResponse() {
        ChatModel stubModel = new StubChatModel("""
                {
                  "category": "DATABASE",
                  "severity": "HIGH",
                  "affectedService": "orders-service",
                  "summary": "PostgreSQL connection pool exhausted in orders-service.",
                  "suggestedTags": ["hikaricp", "postgresql"]
                }
                """);

        IncidentClassificationService service = new IncidentClassificationService(stubModel, validator);
        IncidentClassification result = service.classifyAndValidate(
                "Orders service throws HikariPool-1 connection timeout after 30000ms."
        );

        assertThat(result.category()).isEqualTo(IncidentCategory.DATABASE);
        assertThat(result.severity()).isEqualTo(IncidentSeverity.HIGH);
        assertThat(result.affectedService()).isEqualTo("orders-service");
        assertThat(result.summary()).contains("PostgreSQL");
        assertThat(result.suggestedTags()).containsExactly("hikaricp", "postgresql");
    }

    @Test
    void throwsValidationExceptionWhenRequiredFieldsAreBlank() {
        ChatModel stubModel = new StubChatModel("""
                {
                  "category": "DATABASE",
                  "severity": "HIGH",
                  "affectedService": "",
                  "summary": "",
                  "suggestedTags": ["hikaricp"]
                }
                """);

        IncidentClassificationService service = new IncidentClassificationService(stubModel, validator);

        assertThatThrownBy(() -> service.classifyAndValidate("Connection timeout"))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void rejectsBlankRawDescription() {
        ChatModel stubModel = new StubChatModel("{}");
        IncidentClassificationService service = new IncidentClassificationService(stubModel, validator);

        assertThatThrownBy(() -> service.classifyAndValidate("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static final class StubChatModel implements ChatModel {
        private final String responseJson;

        private StubChatModel(String responseJson) {
            this.responseJson = responseJson;
        }

        @Override
        public ChatResponse chat(ChatRequest chatRequest) {
            return ChatResponse.builder()
                    .aiMessage(AiMessage.from(responseJson))
                    .build();
        }
    }
}
