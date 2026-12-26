package com.incidentops.server.agent;

import com.incidentops.ai.agent.AssistantReply;
import com.incidentops.ai.classification.IncidentCategory;
import com.incidentops.ai.classification.IncidentSeverity;
import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.server.AbstractIntegrationTest;
import com.incidentops.server.agent.dto.AssistantChatRequest;
import com.incidentops.server.incident.IncidentEntity;
import com.incidentops.server.incident.IncidentEscalationRepository;
import com.incidentops.server.incident.IncidentRepository;
import com.incidentops.server.incident.IncidentSource;
import com.incidentops.server.incident.IncidentStatus;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class AssistantIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private IncidentEscalationRepository escalationRepository;

    private UUID incidentId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DELETE FROM chat_messages");
        jdbcTemplate.execute("DELETE FROM incident_escalations");
        jdbcTemplate.execute("DELETE FROM incidents");

        incidentId = UUID.randomUUID();
        IncidentEntity entity = new IncidentEntity(
                incidentId,
                IncidentStatus.CLASSIFIED,
                "alice@example.com",
                IncidentSource.API,
                "HikariPool connection timeout in orders-service",
                Instant.now()
        );
        entity.setCategory(IncidentCategory.DATABASE);
        entity.setSeverity(IncidentSeverity.HIGH);
        entity.setAffectedService("orders-service");
        entity.setSummary("PostgreSQL connection pool exhausted.");
        entity.setSuggestedTags(List.of("hikaricp"));
        incidentRepository.save(entity);
    }

    @Test
    void enforcesConfirmationGuardBeforePersistingEscalationAndSavesMemory() {
        when(chatModel.chat(any(ChatRequest.class)))
                // Turn 1: check service status + attempt escalation without confirmation
                .thenReturn(ChatResponse.builder()
                        .aiMessage(AiMessage.from(ToolExecutionRequest.builder()
                                .id("t-1")
                                .name("getServiceStatus")
                                .arguments("{\"serviceName\":\"orders-service\"}")
                                .build()))
                        .build())
                .thenReturn(ChatResponse.builder()
                        .aiMessage(AiMessage.from(ToolExecutionRequest.builder()
                                .id("t-2")
                                .name("escalateIncident")
                                .arguments("{\"incidentId\":\"" + incidentId
                                        + "\",\"targetTeam\":\"dba-oncall\",\"reason\":\"DB pool saturated\"}")
                                .build()))
                        .build())
                .thenReturn(ChatResponse.builder()
                        .aiMessage(AiMessage.from("orders-service is DEGRADED. Confirm escalation to dba-oncall?"))
                        .build())
                // Turn 2: confirmed escalation
                .thenReturn(ChatResponse.builder()
                        .aiMessage(AiMessage.from(ToolExecutionRequest.builder()
                                .id("t-3")
                                .name("escalateIncident")
                                .arguments("{\"incidentId\":\"" + incidentId
                                        + "\",\"targetTeam\":\"dba-oncall\",\"reason\":\"DB pool saturated\"}")
                                .build()))
                        .build())
                .thenReturn(ChatResponse.builder()
                        .aiMessage(AiMessage.from("Escalation confirmed and recorded for dba-oncall."))
                        .build());

        ResponseEntity<AssistantReply> firstTurn = restTemplate.postForEntity(
                "/api/assistant/chat",
                new AssistantChatRequest(
                        "sre-session-1",
                        AccessLevel.SRE,
                        "Check orders-service and escalate",
                        false,
                        "alice"
                ),
                AssistantReply.class
        );

        assertThat(firstTurn.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(firstTurn.getBody()).isNotNull();
        assertThat(firstTurn.getBody().toolCalls()).containsExactly("getServiceStatus", "escalateIncident");
        assertThat(firstTurn.getBody().pendingConfirmation()).isNotNull();
        assertThat(escalationRepository.findByIncidentIdOrderByCreatedAtDesc(incidentId)).isEmpty();
        assertThat(incidentRepository.findById(incidentId).orElseThrow().getStatus())
                .isEqualTo(IncidentStatus.CLASSIFIED);

        ResponseEntity<AssistantReply> secondTurn = restTemplate.postForEntity(
                "/api/assistant/chat",
                new AssistantChatRequest(
                        "sre-session-1",
                        AccessLevel.SRE,
                        "Yes, confirm escalation",
                        true,
                        "alice"
                ),
                AssistantReply.class
        );

        assertThat(secondTurn.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(secondTurn.getBody()).isNotNull();
        assertThat(secondTurn.getBody().pendingConfirmation()).isNull();
        assertThat(escalationRepository.findByIncidentIdOrderByCreatedAtDesc(incidentId)).hasSize(1);
        assertThat(incidentRepository.findById(incidentId).orElseThrow().getStatus())
                .isEqualTo(IncidentStatus.ESCALATED);

        Integer storedMessages = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_messages WHERE session_id = 'sre-session-1'",
                Integer.class
        );
        assertThat(storedMessages).isGreaterThanOrEqualTo(4);
    }
}
