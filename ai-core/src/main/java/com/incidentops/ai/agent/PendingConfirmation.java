package com.incidentops.ai.agent;

import java.util.UUID;

/**
 * Represents a state-changing tool invocation awaiting explicit human confirmation.
 */
public record PendingConfirmation(
        String action,
        UUID incidentId,
        String targetTeam,
        String reason
) {
}
