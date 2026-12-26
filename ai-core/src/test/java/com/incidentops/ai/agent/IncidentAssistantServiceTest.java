package com.incidentops.ai.agent;

import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RunbookCitation;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.store.memory.chat.InMemoryChatMemoryStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IncidentAssistantServiceTest {

    @Test
    void executesReadOnlyToolsAndBlocksUnconfirmedEscalation() {
        UUID incidentId = UUID.randomUUID();
        IncidentBackendPort backend = mock(IncidentBackendPort.class);
        when(backend.listRecentIncidents("orders-service", 5)).thenReturn(List.of(
                new IncidentBackendPort.IncidentSummaryView(
                        incidentId, "CLASSIFIED", "DATABASE", "HIGH", "orders-service", "Pool exhausted"
                )
        ));

        AtomicInteger turn = new AtomicInteger();
        ChatModel toolCallingStub = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                int step = turn.getAndIncrement();
                if (step == 0) {
                    return ChatResponse.builder()
                            .aiMessage(AiMessage.from(ToolExecutionRequest.builder()
                                    .id("call-1")
                                    .name("listRecentIncidents")
                                    .arguments("{\"serviceName\":\"orders-service\",\"limit\":5}")
                                    .build()))
                            .build();
                }
                if (step == 1) {
                    return ChatResponse.builder()
                            .aiMessage(AiMessage.from(ToolExecutionRequest.builder()
                                    .id("call-2")
                                    .name("escalateIncident")
                                    .arguments("{\"incidentId\":\"" + incidentId
                                            + "\",\"targetTeam\":\"dba-oncall\",\"reason\":\"DB pool saturated\"}")
                                    .build()))
                            .build();
                }
                return ChatResponse.builder()
                        .aiMessage(AiMessage.from("Found 1 HIGH incident. Please confirm escalation to dba-oncall."))
                        .build();
            }
        };

        IncidentTools tools = new IncidentTools(backend);
        IncidentAssistantService service = new IncidentAssistantService(
                toolCallingStub,
                new InMemoryChatMemoryStore(),
                tools
        );

        AssistantReply reply = service.chat(
                "sess-1",
                AccessLevel.SRE,
                "Check orders-service and escalate if needed",
                false,
                "alice"
        );

        assertThat(reply.toolCalls()).containsExactly("listRecentIncidents", "escalateIncident");
        assertThat(reply.pendingConfirmation()).isNotNull();
        assertThat(reply.pendingConfirmation().action()).isEqualTo("ESCALATE_INCIDENT");
        assertThat(reply.pendingConfirmation().incidentId()).isEqualTo(incidentId);
        assertThat(reply.pendingConfirmation().targetTeam()).isEqualTo("dba-oncall");
        verify(backend, never()).escalateIncident(any(), anyString(), anyString(), anyString());
    }

    @Test
    void persistsEscalationWhenExplicitlyConfirmed() {
        UUID incidentId = UUID.randomUUID();
        UUID escalationId = UUID.randomUUID();
        IncidentBackendPort backend = mock(IncidentBackendPort.class);
        when(backend.escalateIncident(incidentId, "dba-oncall", "Confirmed by operator", "alice"))
                .thenReturn(new IncidentBackendPort.EscalationResultView(
                        escalationId, incidentId, "dba-oncall", "ESCALATED"
                ));

        AtomicInteger turn = new AtomicInteger();
        ChatModel toolCallingStub = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                if (turn.getAndIncrement() == 0) {
                    return ChatResponse.builder()
                            .aiMessage(AiMessage.from(ToolExecutionRequest.builder()
                                    .id("call-esc")
                                    .name("escalateIncident")
                                    .arguments("{\"incidentId\":\"" + incidentId
                                            + "\",\"targetTeam\":\"dba-oncall\",\"reason\":\"Confirmed by operator\"}")
                                    .build()))
                            .build();
                }
                return ChatResponse.builder()
                        .aiMessage(AiMessage.from("Escalated incident to dba-oncall."))
                        .build();
            }
        };

        IncidentAssistantService service = new IncidentAssistantService(
                toolCallingStub,
                new InMemoryChatMemoryStore(),
                new IncidentTools(backend)
        );

        AssistantReply reply = service.chat("sess-2", AccessLevel.SRE, "Confirm escalation", true, "alice");

        assertThat(reply.pendingConfirmation()).isNull();
        assertThat(reply.toolCalls()).containsExactly("escalateIncident");
        assertThat(reply.reply()).contains("Escalated");
        verify(backend).escalateIncident(incidentId, "dba-oncall", "Confirmed by operator", "alice");
    }
}
