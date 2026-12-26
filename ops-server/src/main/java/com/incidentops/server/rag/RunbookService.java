package com.incidentops.server.rag;

import com.incidentops.ai.rag.AccessLevel;
import com.incidentops.ai.rag.RunbookRagAnswer;
import com.incidentops.ai.rag.RunbookRagService;
import com.incidentops.ai.rag.TextChunker;
import com.incidentops.server.config.AiMetrics;
import com.incidentops.server.rag.dto.IndexRunbookRequest;
import com.incidentops.server.rag.dto.IndexRunbookResponse;
import com.incidentops.server.rag.dto.RagQueryRequest;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Coordinates runbook chunking, hash-based re-indexing, and RBAC-filtered RAG queries.
 */
@Service
public class RunbookService {

    private final RunbookDocumentRepository documentRepository;
    private final RunbookChunkStore chunkStore;
    private final EmbeddingModel embeddingModel;
    private final TextChunker textChunker;
    private final RunbookRagService ragService;
    private final AiMetrics aiMetrics;

    /**
     * Creates the runbook ingestion and query service.
     */
    public RunbookService(
            RunbookDocumentRepository documentRepository,
            RunbookChunkStore chunkStore,
            EmbeddingModel embeddingModel,
            TextChunker textChunker,
            RunbookRagService ragService,
            AiMetrics aiMetrics
    ) {
        this.documentRepository = documentRepository;
        this.chunkStore = chunkStore;
        this.embeddingModel = embeddingModel;
        this.textChunker = textChunker;
        this.ragService = ragService;
        this.aiMetrics = aiMetrics;
    }

    /**
     * Indexes a runbook document or replaces stale chunks if its content/metadata changed.
     */
    @Transactional
    public IndexRunbookResponse indexRunbook(IndexRunbookRequest request) {
        String contentHash = computeHash(request);
        Optional<RunbookDocumentEntity> existingOpt = documentRepository.findBySourcePath(request.sourcePath());

        if (existingOpt.isPresent()) {
            RunbookDocumentEntity existing = existingOpt.get();
            if (existing.getContentHash().equals(contentHash)) {
                int existingCount = chunkStore.countChunks(existing.getId());
                return new IndexRunbookResponse(existing.getId(), existingCount, false);
            }
            existing.setTitle(request.title());
            existing.setServiceName(request.serviceName());
            existing.setAccessLevel(request.accessLevel());
            existing.setContentHash(contentHash);
            existing.setIndexedAt(Instant.now());
            documentRepository.saveAndFlush(existing);

            chunkStore.deleteByDocumentId(existing.getId());
            int inserted = embedAndStoreChunks(existing, request.content());
            return new IndexRunbookResponse(existing.getId(), inserted, true);
        }

        RunbookDocumentEntity document = new RunbookDocumentEntity(
                UUID.randomUUID(),
                request.title(),
                request.sourcePath(),
                request.serviceName(),
                request.accessLevel(),
                contentHash,
                Instant.now()
        );
        documentRepository.saveAndFlush(document);
        int inserted = embedAndStoreChunks(document, request.content());
        return new IndexRunbookResponse(document.getId(), inserted, false);
    }

    /**
     * Executes a role-filtered RAG query and records latency/usage metrics.
     */
    public RunbookRagAnswer query(RagQueryRequest request) {
        AccessLevel role = request.role() == null ? AccessLevel.PUBLIC : request.role();
        int topK = request.topK() == null ? 4 : request.topK();
        aiMetrics.incrementRagQuery();
        return aiMetrics.recordLlmOperation(
                "rag_query",
                () -> ragService.answer(request.question(), request.serviceName(), role, topK)
        );
    }

    /**
     * Splits runbook content into chunks, generates embeddings, and stores each chunk in pgvector.
     */
    private int embedAndStoreChunks(RunbookDocumentEntity document, String content) {
        List<String> chunks = textChunker.chunk(content);
        for (int i = 0; i < chunks.size(); i++) {
            String chunkText = chunks.get(i);
            float[] vector = embeddingModel.embed(chunkText).content().vector();
            Map<String, Object> metadata = Map.of(
                    "title", document.getTitle(),
                    "sourcePath", document.getSourcePath(),
                    "serviceName", document.getServiceName(),
                    "accessLevel", document.getAccessLevel().name()
            );
            chunkStore.insertChunk(document.getId(), i, chunkText, metadata, vector);
        }
        return chunks.size();
    }

    /**
     * Computes a SHA-256 hex digest across document metadata and content to detect changes.
     */
    private static String computeHash(IndexRunbookRequest request) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String canonical = request.title() + "\n"
                    + request.serviceName() + "\n"
                    + request.accessLevel().name() + "\n"
                    + request.content();
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
