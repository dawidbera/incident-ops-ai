package com.incidentops.server.rag.dto;

import com.incidentops.ai.rag.AccessLevel;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for {@code POST /api/rag/query}.
 */
public record RagQueryRequest(
        @NotBlank(message = "question must not be blank")
        String question,

        String serviceName,

        AccessLevel role,

        @Min(1)
        @Max(20)
        Integer topK
) {
}
