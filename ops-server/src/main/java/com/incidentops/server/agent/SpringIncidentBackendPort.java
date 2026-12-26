package com.incidentops.server.agent;

import com.incidentops.ai.agent.IncidentBackendPort;
import com.incidentops.ai.classification.IncidentSeverity;
import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RunbookCitation;
import com.incidentops.server.incident.IncidentEntity;
import com.incidentops.server.incident.IncidentEscalationEntity;
import com.incidentops.server.incident.IncidentEscalationRepository;
import com.incidentops.server.incident.IncidentNotFoundException;
import com.incidentops.server.incident.IncidentRepository;
import com.incidentops.server.incident.IncidentStatus;
import com.incidentops.server.incident.IncidentVectorStore;
import com.incidentops.server.rag.RunbookChunkStore;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Spring/JPA implementation of {@link IncidentBackendPort} backing the agent's {@code @Tool} layer.
 */
@Component
public class SpringIncidentBackendPort implements IncidentBackendPort {

    private final IncidentRepository incidentRepository;
    private final IncidentEscalationRepository escalationRepository;
    private final IncidentVectorStore vectorStore;
    private final RunbookChunkStore runbookChunkStore;
    private final EmbeddingModel embeddingModel;

    /**
     * Creates the Spring-backed implementation of {@link IncidentBackendPort}.
     */
    public SpringIncidentBackendPort(
            IncidentRepository incidentRepository,
            IncidentEscalationRepository escalationRepository,
            IncidentVectorStore vectorStore,
            RunbookChunkStore runbookChunkStore,
            EmbeddingModel embeddingModel
    ) {
        this.incidentRepository = incidentRepository;
        this.escalationRepository = escalationRepository;
        this.vectorStore = vectorStore;
        this.runbookChunkStore = runbookChunkStore;
        this.embeddingModel = embeddingModel;
    }

    /**
     * Embeds {@code query} and returns up to {@code limit} semantically similar classified incidents.
     */
    @Override
    @Transactional(readOnly = true)
    public List<IncidentSummaryView> findSimilarIncidents(String query, int limit) {
        float[] vector = embeddingModel.embed(query).content().vector();
        List<UUID> ids = vectorStore.findSimilarIncidentIds(vector, null, limit);
        return incidentRepository.findAllById(ids).stream()
                .map(SpringIncidentBackendPort::toSummary)
                .toList();
    }

    /**
     * Lists recent incidents newest-first, normalizing blank service filters to {@code null}.
     */
    @Override
    @Transactional(readOnly = true)
    public List<IncidentSummaryView> listRecentIncidents(String serviceName, int limit) {
        String normalized = (serviceName == null || serviceName.isBlank()) ? null : serviceName.trim();
        return incidentRepository.findFiltered(null, null, normalized).stream()
                .limit(limit)
                .map(SpringIncidentBackendPort::toSummary)
                .toList();
    }

    /**
     * Fetches summary details for {@code incidentId} or throws {@link IncidentNotFoundException}.
     */
    @Override
    @Transactional(readOnly = true)
    public IncidentSummaryView getIncidentDetails(UUID incidentId) {
        IncidentEntity entity = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IncidentNotFoundException(incidentId));
        return toSummary(entity);
    }

    /**
     * Aggregates recent non-failed HIGH/CRITICAL incidents to determine {@code HEALTHY} vs {@code DEGRADED}.
     */
    @Override
    @Transactional(readOnly = true)
    public ServiceHealthView getServiceStatus(String serviceName) {
        List<IncidentEntity> serviceIncidents = incidentRepository.findFiltered(null, null, serviceName);
        long highOrCritical = serviceIncidents.stream()
                .filter(i -> i.getStatus() != IncidentStatus.FAILED)
                .filter(i -> i.getSeverity() == IncidentSeverity.HIGH || i.getSeverity() == IncidentSeverity.CRITICAL)
                .count();
        String health = highOrCritical > 0 ? "DEGRADED" : "HEALTHY";
        return new ServiceHealthView(serviceName, health, highOrCritical, serviceIncidents.size());
    }

    /**
     * Retrieves role-filtered runbook citations matching {@code query} and optional {@code serviceName}.
     */
    @Override
    @Transactional(readOnly = true)
    public List<RunbookCitation> searchRunbooks(String query, String serviceName, AccessLevel role, int limit) {
        return runbookChunkStore.retrieve(query, serviceName, role, limit).stream()
                .map(RunbookCitation::fromChunk)
                .toList();
    }

    /**
     * Marks the incident {@code ESCALATED} and inserts an audit row into {@code incident_escalations}.
     */
    @Override
    @Transactional
    public EscalationResultView escalateIncident(UUID incidentId, String targetTeam, String reason, String confirmedBy) {
        IncidentEntity entity = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IncidentNotFoundException(incidentId));

        entity.setStatus(IncidentStatus.ESCALATED);
        entity.setUpdatedAt(Instant.now());
        incidentRepository.save(entity);

        IncidentEscalationEntity escalation = new IncidentEscalationEntity(
                UUID.randomUUID(),
                incidentId,
                targetTeam,
                reason,
                confirmedBy,
                Instant.now()
        );
        escalationRepository.save(escalation);

        return new EscalationResultView(
                escalation.getId(),
                incidentId,
                targetTeam,
                entity.getStatus().name()
        );
    }

    /**
     * Projects an {@link IncidentEntity} into a compact summary for tool output serialization.
     */
    private static IncidentSummaryView toSummary(IncidentEntity entity) {
        return new IncidentSummaryView(
                entity.getId(),
                entity.getStatus().name(),
                entity.getCategory() == null ? null : entity.getCategory().name(),
                entity.getSeverity() == null ? null : entity.getSeverity().name(),
                entity.getAffectedService(),
                entity.getSummary() != null ? entity.getSummary() : entity.getRawDescription()
        );
    }
}
