package com.incidentops.ai.cli;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Extracts Java exception stack traces and surrounding error context from raw application logs
 * while keeping the payload bounded for local LLM context windows.
 */
public final class LogExtractor {

    private static final Pattern ERROR_LINE = Pattern.compile(
            ".*(Exception|Error|\\bERROR\\b|\\bFATAL\\b|Caused by:|\\s+at\\s+[\\w.$]+\\().*"
    );
    private static final int DEFAULT_MAX_CHARS = 6000;

    private LogExtractor() {
    }

    /**
     * Extracts relevant error and stack-trace blocks from raw log lines.
     */
    public static String extractRelevantSnippet(String rawLog) {
        return extractRelevantSnippet(rawLog, DEFAULT_MAX_CHARS);
    }

    /**
     * Extracts relevant error and stack-trace blocks bounded to {@code maxChars}.
     */
    public static String extractRelevantSnippet(String rawLog, int maxChars) {
        if (rawLog == null || rawLog.isBlank()) {
            return "";
        }
        if (maxChars <= 0) {
            throw new IllegalArgumentException("maxChars must be positive");
        }

        List<String> lines = rawLog.replace("\r\n", "\n").lines().toList();
        boolean[] keep = new boolean[lines.size()];

        for (int i = 0; i < lines.size(); i++) {
            if (ERROR_LINE.matcher(lines.get(i)).matches()) {
                int start = Math.max(0, i - 2);
                int end = Math.min(lines.size() - 1, i + 2);
                for (int j = start; j <= end; j++) {
                    keep[j] = true;
                }
            }
        }

        List<String> selected = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (keep[i]) {
                selected.add(lines.get(i));
            }
        }

        String result = selected.isEmpty()
                ? String.join("\n", lines.subList(Math.max(0, lines.size() - 40), lines.size()))
                : String.join("\n", selected);

        if (result.length() <= maxChars) {
            return result.trim();
        }
        return result.substring(0, maxChars).trim();
    }
}
