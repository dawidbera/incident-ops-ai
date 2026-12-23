package com.incidentops.server.incident;

import java.util.UUID;

/**
 * Thrown when a requested incident cannot be found.
 */
public class IncidentNotFoundException extends RuntimeException {

    public IncidentNotFoundException(UUID incidentId) {
        super("Incident not found: " + incidentId);
    }
}
