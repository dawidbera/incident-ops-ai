package com.incidentops.ai.rag;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.List;
import java.util.Objects;

/**
 * Synthesizes grounded answers from retrieved runbook chunks and attaches verifiable citations.
 */
public class RunbookRagService {

    static final String INSUFFICIENT_CONTEXT_MESSAGE =
            "Insufficient runbook context available for your role and query.";

    private final ChatModel chatModel;
    private final RunbookChunkRetriever retriever;

    /**
     * Creates a RAG synthesis service using the provided chat model and chunk retriever.
     */
    public RunbookRagService(ChatModel chatModel, RunbookChunkRetriever retriever) {
        this.chatModel = Objects.requireNonNull(chatModel, "chatModel must not be null");
        this.retriever = Objects.requireNonNull(retriever, "retriever must not be null");
    }

    /**
     * Retrieves access-filtered runbook chunks and synthesizes a grounded answer with citations.
     */
    public RunbookRagAnswer answer(String question, String serviceName, AccessLevel callerRole, int topK) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question must not be blank");
        }
        AccessLevel effectiveRole = callerRole == null ? AccessLevel.PUBLIC : callerRole;
        int effectiveTopK = topK <= 0 ? 4 : Math.min(topK, 20);

        List<RetrievedChunk> chunks = retriever.retrieve(question, serviceName, effectiveRole, effectiveTopK);
        if (chunks.isEmpty()) {
            return new RunbookRagAnswer(INSUFFICIENT_CONTEXT_MESSAGE, List.of());
        }

        String prompt = buildUserPrompt(question, chunks);
        ChatRequest request = ChatRequest.builder()
                .messages(
                        SystemMessage.from("""
                                You are an SRE runbook assistant. Answer the user's question using ONLY the provided runbook excerpts.
                                Reference source numbers like [1], [2] in your explanation.
                                If the excerpts do not contain the answer, state that clearly without guessing.
                                """),
                        UserMessage.from(prompt)
                )
                .build();

        ChatResponse response = chatModel.chat(request);
        String answerText = response.aiMessage() != null && response.aiMessage().text() != null
                ? response.aiMessage().text().trim()
                : INSUFFICIENT_CONTEXT_MESSAGE;

        List<RunbookCitation> citations = chunks.stream()
                .map(RunbookCitation::fromChunk)
                .toList();

        return new RunbookRagAnswer(answerText, citations);
    }

    /**
     * Formats numbered runbook excerpts and the user question into a grounded prompt.
     */
    private static String buildUserPrompt(String question, List<RetrievedChunk> chunks) {
        StringBuilder sb = new StringBuilder();
        sb.append("Question: ").append(question).append("\n\nRunbook Excerpts:\n");
        for (int i = 0; i < chunks.size(); i++) {
            RetrievedChunk chunk = chunks.get(i);
            sb.append('[').append(i + 1).append("] ")
                    .append(chunk.title())
                    .append(" (").append(chunk.sourcePath()).append(", chunk ").append(chunk.chunkIndex()).append(")\n")
                    .append(chunk.content()).append("\n\n");
        }
        return sb.toString();
    }
}
