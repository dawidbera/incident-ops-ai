package com.incidentops.ai.rag;

import java.util.UUID;

/**
 * Verified citation linking an answer back to an indexed runbook chunk.
 */
public record RunbookCitation(
        UUID documentId,
        String title,
        String sourcePath,
        int chunkIndex,
        String excerpt,
        double score
) {
    /**
     * Builds a citation with a bounded excerpt from a retrieved chunk.
     */
    public static RunbookCitation fromChunk(RetrievedChunk chunk) {
        String content = chunk.content() == null ? "" : chunk.content().trim();
        String excerpt = content.length() <= 200 ? content : content.substring(0, 197) + "...";
        return new RunbookCitation(
                chunk.documentId(),
                chunk.title(),
                chunk.sourcePath(),
                chunk.chunkIndex(),
                excerpt,
                chunk.score()
        );
    }
}
