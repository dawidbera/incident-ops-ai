package com.incidentops.server.agent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link ChatMessageEntity}.
 */
public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, UUID> {

    /**
     * Loads persisted chat turns for a session in chronological order.
     */
    List<ChatMessageEntity> findBySessionIdOrderByCreatedAtAsc(String sessionId);

    /**
     * Deletes all persisted chat turns belonging to {@code sessionId}.
     */
    void deleteBySessionId(String sessionId);
}
