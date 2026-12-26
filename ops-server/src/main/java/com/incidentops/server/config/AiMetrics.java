package com.incidentops.server.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Micrometer metrics facade tracking LLM call latency, classification outcomes, and RAG/agent usage.
 */
@Component
public class AiMetrics {

    private final MeterRegistry registry;
    private final Counter classifiedCounter;
    private final Counter dlqCounter;
    private final Counter ragQueryCounter;
    private final Counter assistantTurnCounter;

    /**
     * Registers IncidentOps AI counters against the Spring Boot {@link MeterRegistry}.
     */
    public AiMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.classifiedCounter = Counter.builder("incidentops.incidents.classified")
                .description("Total incidents successfully classified by LLM")
                .register(registry);
        this.dlqCounter = Counter.builder("incidentops.incidents.dlq")
                .description("Total incidents routed to Dead Letter Queue")
                .register(registry);
        this.ragQueryCounter = Counter.builder("incidentops.rag.queries")
                .description("Total runbook RAG queries executed")
                .register(registry);
        this.assistantTurnCounter = Counter.builder("incidentops.assistant.turns")
                .description("Total operational assistant turns executed")
                .register(registry);
    }

    /**
     * Executes an LLM operation and records wall-clock latency under {@code incidentops.llm.duration}.
     */
    public <T> T recordLlmOperation(String operation, Supplier<T> action) {
        long startNanos = System.nanoTime();
        try {
            return action.get();
        } finally {
            long elapsedNanos = System.nanoTime() - startNanos;
            Timer.builder("incidentops.llm.duration")
                    .tag("operation", operation)
                    .register(registry)
                    .record(Duration.ofNanos(elapsedNanos));
        }
    }

    /**
     * Increments the counter for successfully classified incidents.
     */
    public void incrementClassified() {
        classifiedCounter.increment();
    }

    /**
     * Increments the counter for incidents routed to the Dead Letter Queue.
     */
    public void incrementDlq() {
        dlqCounter.increment();
    }

    /**
     * Increments the counter for executed runbook RAG queries.
     */
    public void incrementRagQuery() {
        ragQueryCounter.increment();
    }

    /**
     * Increments the counter for processed operational assistant turns.
     */
    public void incrementAssistantTurn() {
        assistantTurnCounter.increment();
    }
}
