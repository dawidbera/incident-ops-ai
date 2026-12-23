package com.incidentops.ai.classification;

import dev.langchain4j.model.output.structured.Description;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Structured incident classification extracted by the LLM and validated before persistence.
 */
public record IncidentClassification(
        @Description("Primary incident domain category")
        @NotNull(message = "category must not be null")
        IncidentCategory category,

        @Description("Operational severity level")
        @NotNull(message = "severity must not be null")
        IncidentSeverity severity,

        @Description("Primary affected service or component name, e.g. orders-service")
        @NotBlank(message = "affectedService must not be blank")
        @Size(max = 255, message = "affectedService must not exceed 255 characters")
        String affectedService,

        @Description("Concise one-sentence summary of the incident root issue")
        @NotBlank(message = "summary must not be blank")
        @Size(max = 2000, message = "summary must not exceed 2000 characters")
        String summary,

        @Description("Short lowercase diagnostic tags, at most 10")
        @NotNull(message = "suggestedTags must not be null")
        @Size(max = 10, message = "suggestedTags must contain at most 10 items")
        List<@NotBlank(message = "tag must not be blank") String> suggestedTags
) {
    /**
     * Normalizes tag list to an immutable copy when present.
     */
    public IncidentClassification {
        suggestedTags = suggestedTags == null ? null : List.copyOf(suggestedTags);
    }
}
