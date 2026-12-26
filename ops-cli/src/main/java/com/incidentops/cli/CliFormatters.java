package com.incidentops.cli;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared terminal output formatters for {@code ops-cli} commands.
 */
final class CliFormatters {

    private CliFormatters() {
    }

    /**
     * Prints a numbered list of runbook citations when present.
     */
    static void printCitations(PrintWriter out, JsonNode citationsNode) {
        if (citationsNode == null || !citationsNode.isArray() || citationsNode.isEmpty()) {
            return;
        }
        out.println("\nSources:");
        int idx = 1;
        for (JsonNode citation : citationsNode) {
            String title = citation.path("title").asText("Unknown");
            String sourcePath = citation.path("sourcePath").asText("");
            int chunkIndex = citation.path("chunkIndex").asInt(0);
            double score = citation.path("score").asDouble(0.0);
            out.printf("  [%d] %s (%s#%d, score=%.2f)%n", idx++, title, sourcePath, chunkIndex, score);
        }
    }

    /**
     * Prints a single incident summary including classification fields when available.
     */
    static void printIncident(PrintWriter out, JsonNode incident) {
        out.println("ID:       " + incident.path("id").asText(""));
        out.println("Status:   " + incident.path("status").asText(""));
        String reporter = incident.path("reporter").asText("");
        if (!reporter.isBlank()) {
            out.println("Reporter: " + reporter);
        }
        JsonNode classification = incident.path("classification");
        if (!classification.isMissingNode() && !classification.isNull()) {
            out.println("Category: " + classification.path("category").asText(""));
            out.println("Severity: " + classification.path("severity").asText(""));
            out.println("Service:  " + classification.path("affectedService").asText(""));
            out.println("Summary:  " + classification.path("summary").asText(""));
            JsonNode tagsNode = classification.path("suggestedTags");
            if (tagsNode.isArray() && !tagsNode.isEmpty()) {
                List<String> tags = new ArrayList<>();
                tagsNode.forEach(t -> tags.add(t.asText()));
                out.println("Tags:     " + String.join(", ", tags));
            }
        }
    }
}
