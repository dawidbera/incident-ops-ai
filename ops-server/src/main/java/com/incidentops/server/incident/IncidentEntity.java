package com.incidentops.server.incident;

import com.incidentops.ai.classification.IncidentCategory;
import com.incidentops.ai.classification.IncidentSeverity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * JPA entity representing an incident stored in PostgreSQL.
 *
 * <p>The {@code embedding} pgvector column is managed separately via JDBC to keep JPA validation
 * decoupled from pgvector custom column types.
 */
@Entity
@Table(name = "incidents")
public class IncidentEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private IncidentStatus status;

    @Column(nullable = false, length = 255)
    private String reporter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private IncidentSource source;

    @Column(name = "raw_description", nullable = false, columnDefinition = "TEXT")
    private String rawDescription;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private IncidentCategory category;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private IncidentSeverity severity;

    @Column(name = "affected_service", length = 255)
    private String affectedService;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "suggested_tags", columnDefinition = "jsonb")
    private List<String> suggestedTags;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected IncidentEntity() {
    }

    public IncidentEntity(
            UUID id,
            IncidentStatus status,
            String reporter,
            IncidentSource source,
            String rawDescription,
            Instant createdAt
    ) {
        this.id = id;
        this.status = status;
        this.reporter = reporter;
        this.source = source;
        this.rawDescription = rawDescription;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }

    public String getReporter() {
        return reporter;
    }

    public IncidentSource getSource() {
        return source;
    }

    public String getRawDescription() {
        return rawDescription;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public void setCategory(IncidentCategory category) {
        this.category = category;
    }

    public IncidentSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(IncidentSeverity severity) {
        this.severity = severity;
    }

    public String getAffectedService() {
        return affectedService;
    }

    public void setAffectedService(String affectedService) {
        this.affectedService = affectedService;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public List<String> getSuggestedTags() {
        return suggestedTags;
    }

    public void setSuggestedTags(List<String> suggestedTags) {
        this.suggestedTags = suggestedTags;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
