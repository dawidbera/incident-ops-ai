package com.incidentops.server.incident;

import com.incidentops.ai.classification.IncidentClassification;
import com.incidentops.ai.classification.IncidentClassificationService;
import com.incidentops.ai.classification.IncidentSeverity;
import com.incidentops.server.config.AiMetrics;
import com.incidentops.server.config.RabbitMqConfig;
import com.incidentops.server.incident.dto.CreateIncidentRequest;
import com.incidentops.server.incident.dto.CreateIncidentResponse;
import com.incidentops.server.incident.dto.IncidentResponse;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Coordinates incident submission, asynchronous LLM classification, and querying.
 */
@Service
public class IncidentService implements IncidentStatusUpdater {

    private static final Logger log = LoggerFactory.getLogger(IncidentService.class);

    private final IncidentRepository incidentRepository;
    private final IncidentVectorStore vectorStore;
    private final IncidentClassificationService classificationService;
    private final EmbeddingModel embeddingModel;
    private final RabbitTemplate rabbitTemplate;
    private final TransactionTemplate transactionTemplate;
    private final AiMetrics aiMetrics;

    /**
     * Creates the incident service coordinating persistence, RabbitMQ publishing, and classification.
     */
    public IncidentService(
            IncidentRepository incidentRepository,
            IncidentVectorStore vectorStore,
            IncidentClassificationService classificationService,
            EmbeddingModel embeddingModel,
            RabbitTemplate rabbitTemplate,
            TransactionTemplate transactionTemplate,
            AiMetrics aiMetrics
    ) {
        this.incidentRepository = incidentRepository;
        this.vectorStore = vectorStore;
        this.classificationService = classificationService;
        this.embeddingModel = embeddingModel;
        this.rabbitTemplate = rabbitTemplate;
        this.transactionTemplate = transactionTemplate;
        this.aiMetrics = aiMetrics;
    }

    /**
     * Persists a new incident as {@code PENDING} in a committed transaction, then publishes an
     * ingest message to RabbitMQ so workers never observe uncommitted rows.
     */
    public CreateIncidentResponse submitIncident(CreateIncidentRequest request) {
        IncidentSource source = request.source() == null ? IncidentSource.API : request.source();
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();

        IncidentEntity saved = transactionTemplate.execute(status -> {
            IncidentEntity entity = new IncidentEntity(
                    id,
                    IncidentStatus.PENDING,
                    request.reporter(),
                    source,
                    request.rawDescription(),
                    now
            );
            return incidentRepository.save(entity);
        });

        rabbitTemplate.convertAndSend(
                RabbitMqConfig.INCIDENTS_EXCHANGE,
                RabbitMqConfig.INGEST_ROUTING_KEY,
                new IncidentIngestMessage(id)
        );
        log.info("Queued incident {} for classification", id);

        return new CreateIncidentResponse(saved.getId(), saved.getStatus(), saved.getCreatedAt());
    }

    /**
     * Classifies the queued incident via LangChain4j, computes its embedding, and stores results.
     */
    @Transactional
    public void classifyAndPersist(UUID incidentId) {
        IncidentEntity entity = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IncidentNotFoundException(incidentId));

        IncidentClassification classification = aiMetrics.recordLlmOperation(
                "classify_incident",
                () -> classificationService.classifyAndValidate(entity.getRawDescription())
        );

        entity.setCategory(classification.category());
        entity.setSeverity(classification.severity());
        entity.setAffectedService(classification.affectedService());
        entity.setSummary(classification.summary());
        entity.setSuggestedTags(classification.suggestedTags());
        entity.setStatus(IncidentStatus.CLASSIFIED);
        entity.setUpdatedAt(Instant.now());
        incidentRepository.save(entity);

        String embeddingInput = classification.summary() + "\n" + entity.getRawDescription();
        float[] vector = embeddingModel.embed(embeddingInput).content().vector();
        vectorStore.updateEmbedding(incidentId, vector);
        aiMetrics.incrementClassified();
        log.info("Classified incident {} as {} / {}", incidentId, classification.category(), classification.severity());
    }

    /**
     * Marks an incident {@code FAILED} after RabbitMQ retry exhaustion.
     */
    @Override
    @Transactional
    public void markFailed(UUID incidentId) {
        incidentRepository.findById(incidentId).ifPresent(entity -> {
            entity.setStatus(IncidentStatus.FAILED);
            entity.setUpdatedAt(Instant.now());
            incidentRepository.save(entity);
            aiMetrics.incrementDlq();
        });
    }

    /**
     * Retrieves a single incident by UUID or throws {@link IncidentNotFoundException}.
     */
    @Transactional(readOnly = true)
    public IncidentResponse getIncident(UUID id) {
        IncidentEntity entity = incidentRepository.findById(id)
                .orElseThrow(() -> new IncidentNotFoundException(id));
        return IncidentResponse.from(entity);
    }

    /**
     * Lists incidents matching optional status, severity, and case-insensitive service filters.
     */
    @Transactional(readOnly = true)
    public List<IncidentResponse> listIncidents(IncidentStatus status, IncidentSeverity severity, String service) {
        String normalizedService = (service == null || service.isBlank()) ? null : service.trim();
        return incidentRepository.findFiltered(status, severity, normalizedService).stream()
                .map(IncidentResponse::from)
                .toList();
    }
}
