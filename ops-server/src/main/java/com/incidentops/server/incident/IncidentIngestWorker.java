package com.incidentops.server.incident;

import com.incidentops.server.config.RabbitMqConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ worker consuming queued incident IDs for asynchronous LLM classification.
 */
@Component
public class IncidentIngestWorker {

    private static final Logger log = LoggerFactory.getLogger(IncidentIngestWorker.class);

    private final IncidentService incidentService;

    /**
     * Creates the RabbitMQ worker delegating processing to {@link IncidentService}.
     */
    public IncidentIngestWorker(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    /**
     * Consumes an {@link IncidentIngestMessage} from {@code incidents.ingest}; rejects null IDs.
     */
    @RabbitListener(queues = RabbitMqConfig.INGEST_QUEUE)
    public void onMessage(IncidentIngestMessage message) {
        if (message == null || message.incidentId() == null) {
            throw new IllegalArgumentException("IncidentIngestMessage must contain a non-null incidentId");
        }
        log.debug("Processing incident ingest message for {}", message.incidentId());
        incidentService.classifyAndPersist(message.incidentId());
    }
}
