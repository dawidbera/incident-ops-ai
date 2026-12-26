package com.incidentops.ai.classification;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

import java.util.Objects;
import java.util.Set;

/**
 * Classifies raw incident descriptions via {@link IncidentClassifier} and enforces
 * Bean Validation constraints on the returned structured record.
 */
public class IncidentClassificationService {

    private final IncidentClassifier classifier;
    private final Validator validator;

    /**
     * Creates a classification service backed by the given {@link ChatModel} and {@link Validator}.
     */
    public IncidentClassificationService(ChatModel chatModel, Validator validator) {
        Objects.requireNonNull(chatModel, "chatModel must not be null");
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.classifier = AiServices.create(IncidentClassifier.class, chatModel);
    }

    /**
     * Classifies the raw description and validates the structured response.
     *
     * @param rawDescription incident description text (must not be blank)
     * @return validated {@link IncidentClassification}
     * @throws IllegalArgumentException if input is blank
     * @throws ConstraintViolationException if LLM output violates schema constraints
     */
    public IncidentClassification classifyAndValidate(String rawDescription) {
        if (rawDescription == null || rawDescription.isBlank()) {
            throw new IllegalArgumentException("rawDescription must not be blank");
        }
        IncidentClassification result = classifier.classify(rawDescription);
        if (result == null) {
            throw new IllegalStateException("LLM returned null classification");
        }
        Set<ConstraintViolation<IncidentClassification>> violations = validator.validate(result);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException("Invalid incident classification from LLM", violations);
        }
        return result;
    }
}
