package com.incidentops.server.rag.dto;

import java.util.UUID;

/**
 * Response returned after indexing or updating a runbook document.
 */
public record IndexRunbookResponse(
        UUID documentId,
        int chunksIndexed,
        boolean reindexed
) {
}
