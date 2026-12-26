package com.incidentops.ai.classification;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * LangChain4j declarative AI service extracting structured {@link IncidentClassification}
 * records from raw incident descriptions.
 */
public interface IncidentClassifier {

    /**
     * Extracts structured incident metadata from an unstructured incident report.
     *
     * @param description raw incident text
     * @return structured classification record
     */
    @SystemMessage("""
            You are an expert SRE incident triage engine.
            Classify the incoming incident description into the exact structured fields requested.
            If the affected service is not explicitly named, infer a concise component identifier such as 'unknown-service'.
            Keep suggestedTags short, lowercase, and hyphenated.
            """)
    @UserMessage("Classify this incident report:\n{{description}}")
    IncidentClassification classify(@V("description") String description);
}
