package com.incidentops.server.incident;

import com.incidentops.ai.classification.IncidentCategory;
import com.incidentops.ai.classification.IncidentSeverity;
import com.incidentops.server.config.RabbitMqConfig;
import com.incidentops.server.incident.dto.CreateIncidentRequest;
import com.incidentops.server.incident.dto.CreateIncidentResponse;
import com.incidentops.server.incident.dto.IncidentResponse;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IncidentPipelineIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("pgvector/pgvector:pg16")
            .withDatabaseName("incidentops")
            .withUsername("incidentops")
            .withPassword("incidentops");

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:3-management");

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.rabbitmq.host", RABBITMQ::getHost);
        registry.add("spring.rabbitmq.port", RABBITMQ::getAmqpPort);
        registry.add("spring.rabbitmq.username", () -> "guest");
        registry.add("spring.rabbitmq.password", () -> "guest");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private ChatModel chatModel;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DELETE FROM incident_escalations");
        jdbcTemplate.execute("DELETE FROM incidents");
        while (rabbitTemplate.receive(RabbitMqConfig.DLQ_QUEUE) != null) {
            // Drain leftover DLQ messages between test cases
        }
        float[] vector = new float[384];
        vector[0] = 0.5f;
        when(embeddingModel.embed(anyString())).thenReturn(Response.from(Embedding.from(vector)));
        when(embeddingModel.embed(any(TextSegment.class))).thenReturn(Response.from(Embedding.from(vector)));
    }

    @Test
    void ingestsClassifiesAndPersistsEmbeddingThroughRabbitMq() {
        when(chatModel.chat(any(ChatRequest.class))).thenReturn(ChatResponse.builder()
                .aiMessage(AiMessage.from("""
                        {
                          "category": "DATABASE",
                          "severity": "HIGH",
                          "affectedService": "orders-service",
                          "summary": "PostgreSQL connection pool exhausted.",
                          "suggestedTags": ["hikaricp", "postgres"]
                        }
                        """))
                .build());

        CreateIncidentRequest request = new CreateIncidentRequest(
                "alice@example.com",
                IncidentSource.API,
                "HikariPool-1 - Connection is not available after 30000ms"
        );

        ResponseEntity<CreateIncidentResponse> postResponse = restTemplate.postForEntity(
                "/api/incidents",
                request,
                CreateIncidentResponse.class
        );
        assertThat(postResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(postResponse.getBody()).isNotNull();
        UUID incidentId = postResponse.getBody().id();

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            ResponseEntity<IncidentResponse> getResponse = restTemplate.getForEntity(
                    "/api/incidents/" + incidentId,
                    IncidentResponse.class
            );
            assertThat(getResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(getResponse.getBody()).isNotNull();
            assertThat(getResponse.getBody().status()).isEqualTo(IncidentStatus.CLASSIFIED);
            assertThat(getResponse.getBody().classification().category()).isEqualTo(IncidentCategory.DATABASE);
            assertThat(getResponse.getBody().classification().severity()).isEqualTo(IncidentSeverity.HIGH);
            assertThat(getResponse.getBody().classification().affectedService()).isEqualTo("orders-service");
        });

        Boolean hasEmbedding = jdbcTemplate.queryForObject(
                "SELECT embedding IS NOT NULL FROM incidents WHERE id = ?",
                Boolean.class,
                incidentId
        );
        assertThat(hasEmbedding).isTrue();
    }

    @Test
    void routesToDlqAndMarksFailedWhenClassificationRepeatedlyFails() {
        when(chatModel.chat(any(ChatRequest.class)))
                .thenThrow(new IllegalStateException("Ollama unavailable"));

        CreateIncidentRequest request = new CreateIncidentRequest(
                "bob@example.com",
                IncidentSource.API,
                "Gateway 502 Bad Gateway on /checkout"
        );

        ResponseEntity<CreateIncidentResponse> postResponse = restTemplate.postForEntity(
                "/api/incidents",
                request,
                CreateIncidentResponse.class
        );
        assertThat(postResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        UUID incidentId = postResponse.getBody().id();

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            ResponseEntity<IncidentResponse> getResponse = restTemplate.getForEntity(
                    "/api/incidents/" + incidentId,
                    IncidentResponse.class
            );
            assertThat(getResponse.getBody()).isNotNull();
            assertThat(getResponse.getBody().status()).isEqualTo(IncidentStatus.FAILED);
        });

        Message dlqMessage = rabbitTemplate.receive(RabbitMqConfig.DLQ_QUEUE, 5000);
        assertThat(dlqMessage).isNotNull();
        assertThat(new String(dlqMessage.getBody())).contains(incidentId.toString());
    }
}
