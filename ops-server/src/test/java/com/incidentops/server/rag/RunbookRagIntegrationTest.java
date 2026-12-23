package com.incidentops.server.rag;

import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RunbookRagAnswer;
import com.incidentops.server.AbstractIntegrationTest;
import com.incidentops.server.rag.dto.IndexRunbookRequest;
import com.incidentops.server.rag.dto.IndexRunbookResponse;
import com.incidentops.server.rag.dto.RagQueryRequest;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class RunbookRagIntegrationTest extends AbstractIntegrationTest {

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DELETE FROM runbook_chunks");
        jdbcTemplate.execute("DELETE FROM runbook_documents");

        when(embeddingModel.embed(anyString())).thenAnswer(invocation -> {
            String text = invocation.getArgument(0, String.class);
            float[] vector = new float[384];
            if (text.toLowerCase().contains("secret") || text.toLowerCase().contains("vault")) {
                vector[1] = 1.0f;
            } else {
                vector[0] = 1.0f;
            }
            return Response.from(Embedding.from(vector));
        });
        when(embeddingModel.embed(any(TextSegment.class))).thenAnswer(invocation -> {
            TextSegment seg = invocation.getArgument(0, TextSegment.class);
            float[] vector = new float[384];
            if (seg.text().toLowerCase().contains("secret") || seg.text().toLowerCase().contains("vault")) {
                vector[1] = 1.0f;
            } else {
                vector[0] = 1.0f;
            }
            return Response.from(Embedding.from(vector));
        });
    }

    @Test
    void replacesStaleChunksOnUpdateAndSkipsUnchangedReindex() {
        IndexRunbookRequest initial = new IndexRunbookRequest(
                "Orders DB Runbook",
                "runbooks/orders-db.md",
                "orders-service",
                AccessLevel.DEV,
                "Check pg_stat_activity for idle-in-transaction connections."
        );

        ResponseEntity<IndexRunbookResponse> firstResp = restTemplate.postForEntity(
                "/api/runbooks", initial, IndexRunbookResponse.class
        );
        assertThat(firstResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(firstResp.getBody()).isNotNull();
        assertThat(firstResp.getBody().reindexed()).isFalse();
        assertThat(firstResp.getBody().chunksIndexed()).isEqualTo(1);

        ResponseEntity<IndexRunbookResponse> duplicateResp = restTemplate.postForEntity(
                "/api/runbooks", initial, IndexRunbookResponse.class
        );
        assertThat(duplicateResp.getBody()).isNotNull();
        assertThat(duplicateResp.getBody().reindexed()).isFalse();
        assertThat(duplicateResp.getBody().documentId()).isEqualTo(firstResp.getBody().documentId());

        IndexRunbookRequest updated = new IndexRunbookRequest(
                "Orders DB Runbook",
                "runbooks/orders-db.md",
                "orders-service",
                AccessLevel.DEV,
                "Updated guidance: inspect HikariCP leakDetectionThreshold."
        );

        ResponseEntity<IndexRunbookResponse> updatedResp = restTemplate.postForEntity(
                "/api/runbooks", updated, IndexRunbookResponse.class
        );
        assertThat(updatedResp.getBody()).isNotNull();
        assertThat(updatedResp.getBody().reindexed()).isTrue();

        String storedChunk = jdbcTemplate.queryForObject(
                "SELECT content FROM runbook_chunks WHERE document_id = ?",
                String.class,
                updatedResp.getBody().documentId()
        );
        assertThat(storedChunk).contains("leakDetectionThreshold");
        assertThat(storedChunk).doesNotContain("pg_stat_activity");
    }

    @Test
    void enforcesAccessLevelHierarchyAndReturnsCitations() {
        restTemplate.postForEntity("/api/runbooks", new IndexRunbookRequest(
                "Public Status FAQ",
                "runbooks/public-faq.md",
                "orders-service",
                AccessLevel.PUBLIC,
                "Public health endpoint is /actuator/health."
        ), IndexRunbookResponse.class);

        restTemplate.postForEntity("/api/runbooks", new IndexRunbookRequest(
                "SRE Vault Recovery",
                "runbooks/sre-vault.md",
                "orders-service",
                AccessLevel.SRE,
                "SRE secret vault unseal procedure requires quorum keys."
        ), IndexRunbookResponse.class);

        when(chatModel.chat(any(ChatRequest.class))).thenReturn(ChatResponse.builder()
                .aiMessage(AiMessage.from("Use /actuator/health [1] or follow the SRE secret vault steps [2]."))
                .build());

        // PUBLIC caller must never receive SRE-only chunks
        ResponseEntity<RunbookRagAnswer> publicQuery = restTemplate.postForEntity(
                "/api/rag/query",
                new RagQueryRequest("How to unseal secret vault?", "orders-service", AccessLevel.PUBLIC, 5),
                RunbookRagAnswer.class
        );
        assertThat(publicQuery.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(publicQuery.getBody()).isNotNull();
        assertThat(publicQuery.getBody().citations())
                .extracting("sourcePath")
                .contains("runbooks/public-faq.md")
                .doesNotContain("runbooks/sre-vault.md");

        // SRE caller sees both PUBLIC and SRE chunks
        ResponseEntity<RunbookRagAnswer> sreQuery = restTemplate.postForEntity(
                "/api/rag/query",
                new RagQueryRequest("How to unseal secret vault?", "orders-service", AccessLevel.SRE, 5),
                RunbookRagAnswer.class
        );
        assertThat(sreQuery.getBody()).isNotNull();
        assertThat(sreQuery.getBody().citations())
                .extracting("sourcePath")
                .contains("runbooks/sre-vault.md");
    }
}
