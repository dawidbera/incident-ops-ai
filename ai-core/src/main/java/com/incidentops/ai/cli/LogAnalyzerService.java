package com.incidentops.ai.cli;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

import java.util.Objects;
import java.util.Set;

/**
 * Extracts stack-trace context from raw logs and runs structured {@link LogDiagnosis} analysis.
 */
public class LogAnalyzerService {

    private final LogAnalyzer analyzer;
    private final Validator validator;

    /**
     * Creates a log analyzer service using the given {@link ChatModel} and {@link Validator}.
     */
    public LogAnalyzerService(ChatModel chatModel, Validator validator) {
        Objects.requireNonNull(chatModel, "chatModel must not be null");
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.analyzer = AiServices.create(LogAnalyzer.class, chatModel);
    }

    /**
     * Extracts relevant log lines and produces a validated {@link LogDiagnosis}.
     */
    public LogDiagnosis analyzeLog(String rawLog, String serviceName) {
        String snippet = LogExtractor.extractRelevantSnippet(rawLog);
        if (snippet.isBlank()) {
            throw new IllegalArgumentException("Log input must not be blank");
        }
        String effectiveService = (serviceName == null || serviceName.isBlank()) ? "unknown-service" : serviceName.trim();
        LogDiagnosis diagnosis = analyzer.analyze(effectiveService, snippet);
        if (diagnosis == null) {
            throw new IllegalStateException("LLM returned null diagnosis");
        }
        Set<ConstraintViolation<LogDiagnosis>> violations = validator.validate(diagnosis);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException("Invalid log diagnosis from LLM", violations);
        }
        return diagnosis;
    }
}
