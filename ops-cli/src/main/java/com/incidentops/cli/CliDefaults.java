package com.incidentops.cli;

import com.incidentops.ai.rag.AccessLevel;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Resolves CLI option defaults from explicit flags, {@code INCIDENTOPS_*} environment variables,
 * and safe local fallbacks, and reads positional text arguments or {@code stdin}.
 */
final class CliDefaults {

    static final String DEFAULT_SERVER_URL = "http://localhost:8080";
    static final String DEFAULT_SESSION_ID = "cli-session";

    private CliDefaults() {
    }

    /**
     * Resolves the {@code ops-server} base URL from flag, {@code INCIDENTOPS_SERVER_URL}, or localhost.
     */
    static String resolveServerUrl(String flagValue) {
        return firstNonBlank(flagValue, System.getenv("INCIDENTOPS_SERVER_URL"), DEFAULT_SERVER_URL);
    }

    /**
     * Resolves the incident reporter identifier from flag, {@code INCIDENTOPS_REPORTER}, or OS user.
     */
    static String resolveReporter(String flagValue) {
        String user = System.getProperty("user.name");
        String osFallback = (user == null || user.isBlank()) ? "cli-user@localhost" : user.trim() + "@localhost";
        return firstNonBlank(flagValue, System.getenv("INCIDENTOPS_REPORTER"), osFallback);
    }

    /**
     * Resolves the RBAC {@link AccessLevel} from flag, {@code INCIDENTOPS_ROLE}, or {@link AccessLevel#PUBLIC}.
     */
    static AccessLevel resolveRole(AccessLevel flagValue) {
        if (flagValue != null) {
            return flagValue;
        }
        String envRole = System.getenv("INCIDENTOPS_ROLE");
        if (envRole == null || envRole.isBlank()) {
            return AccessLevel.PUBLIC;
        }
        return AccessLevel.valueOf(envRole.trim().toUpperCase());
    }

    /**
     * Resolves the assistant session ID from flag, {@code INCIDENTOPS_SESSION_ID}, or {@code cli-session}.
     */
    static String resolveSessionId(String flagValue) {
        return firstNonBlank(flagValue, System.getenv("INCIDENTOPS_SESSION_ID"), DEFAULT_SESSION_ID);
    }

    /**
     * Resolves the escalation actor from flag, {@code INCIDENTOPS_ACTOR}, or OS user.
     */
    static String resolveActor(String flagValue) {
        String user = System.getProperty("user.name");
        String osFallback = (user == null || user.isBlank()) ? "operator" : user.trim();
        return firstNonBlank(flagValue, System.getenv("INCIDENTOPS_ACTOR"), osFallback);
    }

    /**
     * Joins positional text arguments with spaces, or reads UTF-8 text from {@code stdin} when {@code "-"} is passed.
     */
    static String resolveTextInput(List<String> parts, InputStream stdin) throws IOException {
        if (parts == null || parts.isEmpty()) {
            throw new IllegalArgumentException("Input text must not be empty.");
        }
        String value;
        if (parts.size() == 1 && "-".equals(parts.get(0))) {
            value = new String(stdin.readAllBytes(), StandardCharsets.UTF_8);
        } else {
            value = String.join(" ", parts);
        }
        if (value.isBlank()) {
            throw new IllegalArgumentException("Input text must not be blank.");
        }
        return value.trim();
    }

    /**
     * Returns the first non-null, non-blank string among the given candidates.
     */
    private static String firstNonBlank(String primary, String secondary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary.trim();
        }
        if (secondary != null && !secondary.isBlank()) {
            return secondary.trim();
        }
        return fallback;
    }
}
