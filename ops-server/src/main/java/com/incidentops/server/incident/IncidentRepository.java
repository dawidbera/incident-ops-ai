package com.incidentops.server.incident;

import com.incidentops.ai.classification.IncidentSeverity;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link IncidentEntity}.
 */
public interface IncidentRepository extends JpaRepository<IncidentEntity, UUID>, JpaSpecificationExecutor<IncidentEntity> {

    /**
     * Queries incidents with optional status, severity, and case-insensitive service filters.
     */
    default List<IncidentEntity> findFiltered(
            IncidentStatus status,
            IncidentSeverity severity,
            String service
    ) {
        Specification<IncidentEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("severity"), severity));
            }
            if (service != null && !service.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("affectedService")), service.trim().toLowerCase()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
