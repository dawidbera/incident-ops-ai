package com.incidentops.server.agent;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hybrid {@link ChatMemoryStore} maintaining active LangChain4j tool/message state in memory
 * while persisting conversational turns ({@code USER}, {@code ASSISTANT}, {@code SYSTEM}) to
 * PostgreSQL {@code chat_messages}.
 */
@Component
public class PostgresChatMemoryStore implements ChatMemoryStore {

    private final ChatMessageRepository repository;
    private final Map<String, List<ChatMessage>> sessionCache = new ConcurrentHashMap<>();

    /**
     * Creates the hybrid memory store backed by {@link ChatMessageRepository}.
     */
    public PostgresChatMemoryStore(ChatMessageRepository repository) {
        this.repository = repository;
    }

    /**
     * Returns active session messages from cache or reloads persisted turns from PostgreSQL.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ChatMessage> getMessages(Object memoryId) {
        String sessionId = String.valueOf(memoryId);
        List<ChatMessage> cached = sessionCache.get(sessionId);
        if (cached != null) {
            return new ArrayList<>(cached);
        }

        List<ChatMessageEntity> rows = repository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        List<ChatMessage> loaded = new ArrayList<>(rows.size());
        for (ChatMessageEntity row : rows) {
            ChatMessage restored = toChatMessage(row);
            if (restored != null) {
                loaded.add(restored);
            }
        }
        sessionCache.put(sessionId, loaded);
        return new ArrayList<>(loaded);
    }

    /**
     * Updates the in-memory session cache and synchronizes durable {@code USER}/{@code ASSISTANT}/{@code SYSTEM} turns to PostgreSQL.
     */
    @Override
    @Transactional
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String sessionId = String.valueOf(memoryId);
        sessionCache.put(sessionId, new ArrayList<>(messages));

        repository.deleteBySessionId(sessionId);
        Instant base = Instant.now();
        int offset = 0;
        for (ChatMessage message : messages) {
            ChatMessageEntity entity = toEntity(sessionId, message, base.plusMillis(offset++));
            if (entity != null) {
                repository.save(entity);
            }
        }
    }

    /**
     * Clears both cached and persisted messages for the specified session.
     */
    @Override
    @Transactional
    public void deleteMessages(Object memoryId) {
        String sessionId = String.valueOf(memoryId);
        sessionCache.remove(sessionId);
        repository.deleteBySessionId(sessionId);
    }

    /**
     * Reconstructs a LangChain4j {@link ChatMessage} from a stored database row.
     */
    private static ChatMessage toChatMessage(ChatMessageEntity entity) {
        return switch (entity.getRole()) {
            case "SYSTEM" -> SystemMessage.from(entity.getContent());
            case "USER" -> UserMessage.from(entity.getContent());
            case "ASSISTANT" -> AiMessage.from(entity.getContent());
            default -> null;
        };
    }

    /**
     * Maps a text-bearing {@link ChatMessage} to a {@link ChatMessageEntity}, skipping intermediate tool-call frames.
     */
    private static ChatMessageEntity toEntity(String sessionId, ChatMessage message, Instant timestamp) {
        if (message instanceof SystemMessage sys && sys.text() != null && !sys.text().isBlank()) {
            return new ChatMessageEntity(UUID.randomUUID(), sessionId, "SYSTEM", sys.text(), timestamp);
        }
        if (message instanceof UserMessage usr && usr.singleText() != null && !usr.singleText().isBlank()) {
            return new ChatMessageEntity(UUID.randomUUID(), sessionId, "USER", usr.singleText(), timestamp);
        }
        if (message instanceof AiMessage ai && ai.text() != null && !ai.text().isBlank() && !ai.hasToolExecutionRequests()) {
            return new ChatMessageEntity(UUID.randomUUID(), sessionId, "ASSISTANT", ai.text(), timestamp);
        }
        return null;
    }
}
