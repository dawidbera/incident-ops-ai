package com.incidentops.server.rag;

import com.incidentops.ai.rag.RunbookRagAnswer;
import com.incidentops.server.rag.dto.IndexRunbookRequest;
import com.incidentops.server.rag.dto.IndexRunbookResponse;
import com.incidentops.server.rag.dto.RagQueryRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for runbook ingestion and RAG queries.
 */
@RestController
@RequestMapping("/api")
public class RunbookController {

    private final RunbookService runbookService;

    /**
     * Creates the runbook RAG controller backed by {@link RunbookService}.
     */
    public RunbookController(RunbookService runbookService) {
        this.runbookService = runbookService;
    }

    /**
     * Indexes a runbook document or updates its chunks if the content hash changed.
     */
    @PostMapping("/runbooks")
    @ResponseStatus(HttpStatus.CREATED)
    public IndexRunbookResponse indexRunbook(@Valid @RequestBody IndexRunbookRequest request) {
        return runbookService.indexRunbook(request);
    }

    /**
     * Answers a technical question using RBAC-filtered runbook retrieval and citations.
     */
    @PostMapping("/rag/query")
    public RunbookRagAnswer queryRag(@Valid @RequestBody RagQueryRequest request) {
        return runbookService.query(request);
    }
}
