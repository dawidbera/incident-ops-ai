package com.incidentops.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Short Picocli subcommand submitting an incident report via {@code POST /api/incidents}
 * and optionally polling until classification completes.
 */
@Command(
        name = "report",
        mixinStandardHelpOptions = true,
        description = "Submit an incident description with optional --wait for AI classification."
)
public class ReportCommand implements Callable<Integer> {

    @Parameters(
            index = "0",
            arity = "1..*",
            description = "Incident description (quotes optional), or '-' to read from stdin."
    )
    private List<String> descriptionParts;

    @Option(names = {"-R", "--reporter"}, description = "Reporter email/identifier (default: INCIDENTOPS_REPORTER or OS user).")
    private String reporter;

    @Option(names = {"-w", "--wait"}, description = "Wait for asynchronous LLM classification to finish.")
    private boolean wait;

    @Option(names = "--wait-seconds", defaultValue = "30", description = "Maximum seconds to poll when --wait is enabled.")
    private int waitSeconds = 30;

    @Option(names = {"-u", "--server-url"}, description = "ops-server base URL (default: INCIDENTOPS_SERVER_URL or http://localhost:8080).")
    private String serverUrl;

    @Option(names = {"-f", "--format"}, defaultValue = "text", description = "Output format: text or json.")
    private OutputFormat format = OutputFormat.text;

    private final InputStream stdin;
    private final PrintWriter out;
    private final PrintWriter err;
    private final long pollIntervalMillis;
    private final ObjectMapper objectMapper;

    /**
     * Default constructor used by Picocli at runtime.
     */
    public ReportCommand() {
        this(System.in, new PrintWriter(System.out, true), new PrintWriter(System.err, true), 1000L);
    }

    /**
     * Package-private constructor for deterministic tests with custom streams and poll interval.
     */
    ReportCommand(InputStream stdin, PrintWriter out, PrintWriter err, long pollIntervalMillis) {
        this.stdin = stdin;
        this.out = out;
        this.err = err;
        this.pollIntervalMillis = Math.max(1L, pollIntervalMillis);
        this.objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Submits the incident, optionally polls until classified, and prints text or JSON output.
     */
    @Override
    public Integer call() {
        try {
            String description = CliDefaults.resolveTextInput(descriptionParts, stdin);
            String targetUrl = CliDefaults.resolveServerUrl(serverUrl);
            String effectiveReporter = CliDefaults.resolveReporter(reporter);

            OpsServerClient client = new OpsServerClient(objectMapper);
            JsonNode created = client.submitIncident(targetUrl, effectiveReporter, description);
            JsonNode result = wait
                    ? pollUntilClassified(client, targetUrl, created.path("id").asText())
                    : created;

            if (format == OutputFormat.json) {
                out.println(objectMapper.writeValueAsString(result));
                return 0;
            }

            CliFormatters.printIncident(out, result);
            return 0;
        } catch (Exception ex) {
            err.println("Error: " + ex.getMessage());
            return 1;
        }
    }

    /**
     * Polls {@code GET /api/incidents/{id}} until status leaves {@code PENDING} or timeout elapses.
     */
    private JsonNode pollUntilClassified(OpsServerClient client, String serverUrl, String incidentId)
            throws IOException, InterruptedException {
        long deadlineNanos = System.nanoTime() + Math.max(1, waitSeconds) * 1_000_000_000L;
        JsonNode latest = client.getIncident(serverUrl, incidentId);
        while ("PENDING".equalsIgnoreCase(latest.path("status").asText()) && System.nanoTime() < deadlineNanos) {
            Thread.sleep(pollIntervalMillis);
            latest = client.getIncident(serverUrl, incidentId);
        }
        return latest;
    }
}
