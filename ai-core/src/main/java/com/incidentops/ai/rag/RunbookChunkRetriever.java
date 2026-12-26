package com.incidentops.ai.rag;

import java.util.List;

/**
 * Port abstracting runbook chunk retrieval with role-based access filtering.
 */
public interface RunbookChunkRetriever {

    /**
     * Retrieves up to {@code topK} chunks matching {@code question} and allowed for {@code callerRole}.
     */
    List<RetrievedChunk> retrieve(String question, String serviceName, AccessLevel callerRole, int topK);
}
