package com.incidentops.ai.rag;

import java.util.List;

/**
 * Grounded RAG answer accompanied by verified source citations.
 */
public record RunbookRagAnswer(
        String answer,
        List<RunbookCitation> citations
) {
    public RunbookRagAnswer {
        citations = citations == null ? List.of() : List.copyOf(citations);
    }
}
