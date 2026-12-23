package com.incidentops.ai.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextChunkerTest {

    @Test
    void returnsSingleChunkForShortText() {
        TextChunker chunker = new TextChunker(200, 40);
        List<String> chunks = chunker.chunk("Short runbook text.");
        assertThat(chunks).containsExactly("Short runbook text.");
    }

    @Test
    void splitsLongTextWithOverlapDeterministically() {
        TextChunker chunker = new TextChunker(60, 15);
        String content = "Check active connections in pg_stat_activity.\n\n"
                + "Verify HikariCP maximumPoolSize and connectionTimeout settings.\n\n"
                + "Restart degraded pods only after draining traffic.";

        List<String> first = chunker.chunk(content);
        List<String> second = chunker.chunk(content);

        assertThat(first).hasSizeGreaterThan(1);
        assertThat(first).isEqualTo(second);
        assertThat(first).allMatch(chunk -> !chunk.isBlank() && chunk.length() <= 60);
    }

    @Test
    void returnsEmptyForBlankInput() {
        TextChunker chunker = new TextChunker();
        assertThat(chunker.chunk("   \n ")).isEmpty();
    }
}
