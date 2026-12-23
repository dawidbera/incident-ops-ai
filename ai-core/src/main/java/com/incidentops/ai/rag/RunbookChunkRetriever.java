package com.incidentops.ai.rag;

import java.util.List;

/**
 * Port abstracting runbook chunk retrieval with role-based access filtering.
 */
public interface RunbookChunkRetriever {

    List<RetrievedChunk> retrieve(String question, String serviceName, AccessLevel callerRole, int topK);
}
