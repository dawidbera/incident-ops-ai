package com.incidentops.server.incident;

import com.incidentops.ai.classification.IncidentSeverity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link IncidentEntity}.
 */
public interface IncidentRepository extends JpaRepository<IncidentEntity, UUID> {

    @Query("""
            SELECT i FROM IncidentEntity i
            WHERE (:status IS NULL OR i.status = :status)
              AND (:severity IS NULL OR i.severity = :severity)
              AND (:service IS NULL OR LOWER(i.affectedService) = LOWER(:service))
            ORDER BY i.createdAt DESC
            """)
    List<IncidentEntity> findFiltered(
            @Param("status") IncidentStatus status,
            @Param("severity") IncidentSeverity severity,
            @Param("service") String service
    );
}
