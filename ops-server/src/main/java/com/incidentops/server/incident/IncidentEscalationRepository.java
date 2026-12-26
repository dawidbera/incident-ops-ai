package com.incidentops.server.incident;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link IncidentEscalationEntity}.
 */
public interface IncidentEscalationRepository extends JpaRepository<IncidentEscalationEntity, UUID> {

    /**
     * Returns all escalations recorded for an incident ordered newest-first.
     */
    List<IncidentEscalationEntity> findByIncidentIdOrderByCreatedAtDesc(UUID incidentId);
}
