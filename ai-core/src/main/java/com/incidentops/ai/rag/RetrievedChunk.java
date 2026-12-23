package com.incidentops.ai.rag;

import java.util.UUID;

/**
 * Single runbook chunk returned from vector retrieval before synthesis.
 */
public record RetrievedChunk(
        UUID documentId,
        String title,
        String sourcePath,
        int chunkIndex,
        String content,
        double score
) {
}
