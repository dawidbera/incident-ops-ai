package com.incidentops.ai.cli;

import dev.langchain4j.model.output.structured.Description;
import jakarta.validation.constraints.NotBlank;

/**
 * Structured developer diagnosis produced from an application log or stack trace.
 */
public record LogDiagnosis(
        @Description("Concise explanation of the root cause of the failure")
        @NotBlank(message = "rootCause must not be blank")
        String rootCause,

        @Description("Most likely Java class or component responsible, e.g. OrderRepository")
        @NotBlank(message = "suspectedClass must not be blank")
        String suspectedClass,

        @Description("Concrete recommended code or configuration fix")
        @NotBlank(message = "suggestedFix must not be blank")
        String suggestedFix,

        @Description("Short JUnit 5 test idea or skeleton to reproduce and guard against regression")
        @NotBlank(message = "suggestedJunitTest must not be blank")
        String suggestedJunitTest
) {
}
