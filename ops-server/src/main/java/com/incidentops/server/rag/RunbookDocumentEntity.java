package com.incidentops.server.rag;

import com.incidentops.ai.rag.AccessLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity tracking indexed runbook documents and their content hashes.
 */
@Entity
@Table(name = "runbook_documents")
public class RunbookDocumentEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "source_path", nullable = false, unique = true, length = 512)
    private String sourcePath;

    @Column(name = "service_name", nullable = false, length = 255)
    private String serviceName;

    @Enumerated(EnumType.STRING)
    @Column(name = "access_level", nullable = false, length = 32)
    private AccessLevel accessLevel;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "indexed_at", nullable = false)
    private Instant indexedAt;

    protected RunbookDocumentEntity() {
    }

    public RunbookDocumentEntity(
            UUID id,
            String title,
            String sourcePath,
            String serviceName,
            AccessLevel accessLevel,
            String contentHash,
            Instant indexedAt
    ) {
        this.id = id;
        this.title = title;
        this.sourcePath = sourcePath;
        this.serviceName = serviceName;
        this.accessLevel = accessLevel;
        this.contentHash = contentHash;
        this.indexedAt = indexedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSourcePath() {
        return sourcePath;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public AccessLevel getAccessLevel() {
        return accessLevel;
    }

    public void setAccessLevel(AccessLevel accessLevel) {
        this.accessLevel = accessLevel;
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash(String contentHash) {
        this.contentHash = contentHash;
    }

    public Instant getIndexedAt() {
        return indexedAt;
    }

    public void setIndexedAt(Instant indexedAt) {
        this.indexedAt = indexedAt;
    }
}
