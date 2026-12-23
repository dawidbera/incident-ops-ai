package com.incidentops.server.rag.dto;

import com.incidentops.ai.rag.AccessLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for {@code POST /api/runbooks}.
 */
public record IndexRunbookRequest(
        @NotBlank(message = "title must not be blank")
        @Size(max = 255, message = "title must not exceed 255 characters")
        String title,

        @NotBlank(message = "sourcePath must not be blank")
        @Size(max = 512, message = "sourcePath must not exceed 512 characters")
        String sourcePath,

        @NotBlank(message = "serviceName must not be blank")
        @Size(max = 255, message = "serviceName must not exceed 255 characters")
        String serviceName,

        @NotNull(message = "accessLevel must not be null")
        AccessLevel accessLevel,

        @NotBlank(message = "content must not be blank")
        String content
) {
}
