package com.incidentops.server.rag;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link RunbookDocumentEntity}.
 */
public interface RunbookDocumentRepository extends JpaRepository<RunbookDocumentEntity, UUID> {

    Optional<RunbookDocumentEntity> findBySourcePath(String sourcePath);
}
