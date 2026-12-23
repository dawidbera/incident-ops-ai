package com.incidentops.server.incident;

import java.util.UUID;

/**
 * RabbitMQ payload queued for asynchronous incident classification.
 */
public record IncidentIngestMessage(UUID incidentId) {
}
