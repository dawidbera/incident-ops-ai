package com.incidentops.server.incident;

import java.util.UUID;

/**
 * Narrow callback used by RabbitMQ DLQ recovery to mark exhausted incidents as {@code FAILED}
 * without introducing circular bean dependencies.
 */
public interface IncidentStatusUpdater {

    void markFailed(UUID incidentId);
}
