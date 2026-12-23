package com.incidentops.server.incident;

/**
 * Lifecycle statuses of an incident record.
 */
public enum IncidentStatus {
    PENDING,
    CLASSIFIED,
    FAILED,
    ESCALATED
}
