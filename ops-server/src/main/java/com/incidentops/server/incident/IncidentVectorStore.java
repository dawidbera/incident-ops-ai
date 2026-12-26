package com.incidentops.server.incident;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * JDBC helper for reading and writing {@code pgvector} embeddings on {@code incidents}.
 */
@Component
public class IncidentVectorStore {

    private final JdbcTemplate jdbcTemplate;

    /**
     * Creates a pgvector helper using the application {@link JdbcTemplate}.
     */
    public IncidentVectorStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Stores a pgvector embedding for the specified incident row.
     */
    public void updateEmbedding(UUID incidentId, float[] vector) {
        if (vector == null || vector.length == 0) {
            return;
        }
        String literal = toVectorLiteral(vector);
        jdbcTemplate.update(
                "UPDATE incidents SET embedding = CAST(? AS vector) WHERE id = ?",
                literal,
                incidentId
        );
    }

    /**
     * Finds up to {@code limit} classified incidents ordered by cosine distance to the query vector.
     */
    public List<UUID> findSimilarIncidentIds(float[] queryVector, UUID excludeId, int limit) {
        String literal = toVectorLiteral(queryVector);
        return jdbcTemplate.query(
                """
                SELECT id
                FROM incidents
                WHERE embedding IS NOT NULL
                  AND status IN ('CLASSIFIED', 'ESCALATED')
                  AND (? IS NULL OR id <> ?)
                ORDER BY embedding <=> CAST(? AS vector)
                LIMIT ?
                """,
                (rs, rowNum) -> UUID.fromString(rs.getString("id")),
                excludeId,
                excludeId,
                literal,
                limit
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
