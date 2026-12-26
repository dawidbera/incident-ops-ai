package com.incidentops.server.incident;

import java.util.UUID;

/**
 * Narrow callback used by RabbitMQ DLQ recovery to mark exhausted incidents as {@code FAILED}
 * without introducing circular bean dependencies.
 */
public interface IncidentStatusUpdater {

    /**
     * Marks the given incident as {@code FAILED} when message retries are exhausted.
     */
    void markFailed(UUID incidentId);
}
