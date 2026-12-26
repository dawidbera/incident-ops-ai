package com.incidentops.server.rag;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RetrievedChunk;
import com.incidentops.ai.rag.RunbookChunkRetriever;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JDBC/pgvector repository managing {@code runbook_chunks} persistence and RBAC-filtered retrieval.
 */
@Component
public class RunbookChunkStore implements RunbookChunkRetriever {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final EmbeddingModel embeddingModel;
    private final ObjectMapper objectMapper;

    /**
     * Creates the pgvector runbook chunk store.
     */
    public RunbookChunkStore(
            NamedParameterJdbcTemplate jdbcTemplate,
            EmbeddingModel embeddingModel,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.embeddingModel = embeddingModel;
        this.objectMapper = objectMapper;
    }

    /**
     * Counts indexed chunks belonging to {@code documentId}.
     */
    public int countChunks(UUID documentId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM runbook_chunks WHERE document_id = :documentId",
                Map.of("documentId", documentId),
                Integer.class
        );
        return count == null ? 0 : count;
    }

    /**
     * Removes all existing chunks for {@code documentId} prior to re-indexing.
     */
    public void deleteByDocumentId(UUID documentId) {
        jdbcTemplate.update(
                "DELETE FROM runbook_chunks WHERE document_id = :documentId",
                Map.of("documentId", documentId)
        );
    }

    /**
     * Inserts a single chunk along with serialized JSON metadata and its pgvector embedding.
     */
    public void insertChunk(
            UUID documentId,
            int chunkIndex,
            String content,
            Map<String, Object> metadata,
            float[] vector
    ) {
        String metadataJson;
        try {
            metadataJson = objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize chunk metadata", e);
        }
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("documentId", documentId)
                .addValue("chunkIndex", chunkIndex)
                .addValue("content", content)
                .addValue("metadata", metadataJson)
                .addValue("embedding", toVectorLiteral(vector));

        jdbcTemplate.update(
                """
                INSERT INTO runbook_chunks (id, document_id, chunk_index, content, metadata, embedding)
                VALUES (:id, :documentId, :chunkIndex, :content, CAST(:metadata AS jsonb), CAST(:embedding AS vector))
                """,
                params
        );
    }

    /**
     * Executes cosine similarity search filtered by {@code callerRole} visibility and optional service name.
     */
    @Override
    public List<RetrievedChunk> retrieve(String question, String serviceName, AccessLevel callerRole, int topK) {
        float[] queryVector = embeddingModel.embed(question).content().vector();
        List<String> allowedLevels = callerRole.visibleLevelNames();
        String normalizedService = (serviceName == null || serviceName.isBlank()) ? null : serviceName.trim();

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("queryVector", toVectorLiteral(queryVector))
                .addValue("allowedLevels", allowedLevels)
                .addValue("serviceName", normalizedService)
                .addValue("topK", topK);

        return jdbcTemplate.query(
                """
                SELECT d.id AS document_id,
                       d.title AS title,
                       d.source_path AS source_path,
                       c.chunk_index AS chunk_index,
                       c.content AS content,
                       (1.0 - (c.embedding <=> CAST(:queryVector AS vector))) AS score
                FROM runbook_chunks c
                JOIN runbook_documents d ON d.id = c.document_id
                WHERE d.access_level IN (:allowedLevels)
                  AND (:serviceName IS NULL OR LOWER(d.service_name) = LOWER(:serviceName))
                ORDER BY c.embedding <=> CAST(:queryVector AS vector) ASC
                LIMIT :topK
                """,
                params,
                (rs, rowNum) -> new RetrievedChunk(
                        UUID.fromString(rs.getString("document_id")),
                        rs.getString("title"),
                        rs.getString("source_path"),
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        rs.getDouble("score")
                )
        );
    }

    /**
     * Formats a float array into pgvector's bracketed text representation.
     */
    private static String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 8 + 2);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
