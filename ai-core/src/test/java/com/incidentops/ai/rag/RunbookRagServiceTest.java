package com.incidentops.ai.rag;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class RunbookRagServiceTest {

    @Test
    void returnsInsufficientContextWithoutCallingLlmWhenNoChunksMatch() {
        AtomicBoolean called = new AtomicBoolean(false);
        ChatModel chatModel = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                called.set(true);
                return ChatResponse.builder().aiMessage(AiMessage.from("should not run")).build();
            }
        };
        RunbookChunkRetriever emptyRetriever = (q, service, role, topK) -> List.of();

        RunbookRagService service = new RunbookRagService(chatModel, emptyRetriever);
        RunbookRagAnswer answer = service.answer("How to restart DB?", "orders-service", AccessLevel.PUBLIC, 4);

        assertThat(called).isFalse();
        assertThat(answer.answer()).isEqualTo(RunbookRagService.INSUFFICIENT_CONTEXT_MESSAGE);
        assertThat(answer.citations()).isEmpty();
    }

    @Test
    void synthesizesAnswerAndAttachesVerifiedCitations() {
        UUID docId = UUID.randomUUID();
        ChatModel stubModel = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                return ChatResponse.builder()
                        .aiMessage(AiMessage.from("Check pg_stat_activity [1] before increasing pool size."))
                        .build();
            }
        };
        RunbookChunkRetriever retriever = (q, service, role, topK) -> List.of(
                new RetrievedChunk(docId, "DB Runbook", "runbooks/db.md", 0, "Check pg_stat_activity.", 0.91)
        );

        RunbookRagService service = new RunbookRagService(stubModel, retriever);
        RunbookRagAnswer answer = service.answer("Pool exhausted?", "orders-service", AccessLevel.DEV, 4);

        assertThat(answer.answer()).contains("pg_stat_activity");
        assertThat(answer.citations()).hasSize(1);
        assertThat(answer.citations().getFirst().documentId()).isEqualTo(docId);
        assertThat(answer.citations().getFirst().sourcePath()).isEqualTo("runbooks/db.md");
        assertThat(answer.citations().getFirst().score()).isEqualTo(0.91);
    }

    @Test
    void enforcesAccessLevelHierarchy() {
        assertThat(AccessLevel.PUBLIC.visibleLevels()).containsExactly(AccessLevel.PUBLIC);
        assertThat(AccessLevel.DEV.visibleLevels()).containsExactlyInAnyOrder(AccessLevel.PUBLIC, AccessLevel.DEV);
        assertThat(AccessLevel.SRE.visibleLevels()).containsExactlyInAnyOrder(
                AccessLevel.PUBLIC, AccessLevel.DEV, AccessLevel.SRE
        );
    }
}
