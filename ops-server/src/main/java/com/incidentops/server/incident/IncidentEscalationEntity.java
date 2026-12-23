package com.incidentops.server.incident;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity recording confirmed incident escalations.
 */
@Entity
@Table(name = "incident_escalations")
public class IncidentEscalationEntity {

    @Id
    private UUID id;

    @Column(name = "incident_id", nullable = false)
    private UUID incidentId;

    @Column(name = "target_team", nullable = false, length = 255)
    private String targetTeam;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "confirmed_by", nullable = false, length = 255)
    private String confirmedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IncidentEscalationEntity() {
    }

    public IncidentEscalationEntity(
            UUID id,
            UUID incidentId,
            String targetTeam,
            String reason,
            String confirmedBy,
            Instant createdAt
    ) {
        this.id = id;
        this.incidentId = incidentId;
        this.targetTeam = targetTeam;
        this.reason = reason;
        this.confirmedBy = confirmedBy;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getIncidentId() {
        return incidentId;
    }

    public String getTargetTeam() {
        return targetTeam;
    }

    public String getReason() {
        return reason;
    }

    public String getConfirmedBy() {
        return confirmedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
