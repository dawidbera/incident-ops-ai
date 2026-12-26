package com.incidentops.ai.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic text chunker splitting markdown/plain-text runbooks into overlapping windows.
 */
public final class TextChunker {

    private static final int DEFAULT_MAX_CHARS = 800;
    private static final int DEFAULT_OVERLAP_CHARS = 120;

    private final int maxChars;
    private final int overlapChars;

    /**
     * Creates a chunker with default window size (800 chars) and overlap (120 chars).
     */
    public TextChunker() {
        this(DEFAULT_MAX_CHARS, DEFAULT_OVERLAP_CHARS);
    }

    /**
     * Creates a chunker with explicit bounds; requires {@code 0 <= overlapChars < maxChars}.
     */
    public TextChunker(int maxChars, int overlapChars) {
        if (maxChars <= 0) {
            throw new IllegalArgumentException("maxChars must be positive");
        }
        if (overlapChars < 0 || overlapChars >= maxChars) {
            throw new IllegalArgumentException("overlapChars must be in [0, maxChars)");
        }
        this.maxChars = maxChars;
        this.overlapChars = overlapChars;
    }

    /**
     * Splits input text deterministically into non-blank trimmed chunks.
     */
    public List<String> chunk(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = text.replace("\r\n", "\n").trim();
        if (normalized.length() <= maxChars) {
            return List.of(normalized);
        }

        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int maxEnd = Math.min(normalized.length(), start + maxChars);
            int end = maxEnd;
            if (maxEnd < normalized.length()) {
                int breakPoint = findBreakPoint(normalized, start, maxEnd);
                if (breakPoint > start + (maxChars / 3)) {
                    end = breakPoint;
                }
            }
            String piece = normalized.substring(start, end).trim();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            if (end >= normalized.length()) {
                break;
            }
            int nextStart = Math.max(start + 1, end - overlapChars);
            start = nextStart;
        }
        return List.copyOf(chunks);
    }

    /**
     * Finds the nearest paragraph, line, or word boundary before {@code maxEnd}.
     */
    private static int findBreakPoint(String text, int start, int maxEnd) {
        int paragraphBreak = text.lastIndexOf("\n\n", maxEnd);
        if (paragraphBreak > start) {
            return paragraphBreak;
        }
        int lineBreak = text.lastIndexOf('\n', maxEnd);
        if (lineBreak > start) {
            return lineBreak;
        }
        int spaceBreak = text.lastIndexOf(' ', maxEnd);
        return spaceBreak > start ? spaceBreak : maxEnd;
    }
}
