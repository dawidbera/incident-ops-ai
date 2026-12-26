package com.incidentops.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.PrintWriter;
import java.util.concurrent.Callable;

/**
 * Short Picocli subcommand inspecting a single incident or listing recent incidents
 * from {@code ops-server}.
 */
@Command(
        name = "status",
        mixinStandardHelpOptions = true,
        description = "Check a specific incident by ID or list recent incidents."
)
public class StatusCommand implements Callable<Integer> {

    @Parameters(
            index = "0",
            arity = "0..1",
            description = "Optional incident UUID; omit to list incidents."
    )
    private String incidentId;

    @Option(names = "--status", description = "Filter list by status (PENDING, CLASSIFIED, FAILED, ESCALATED).")
    private String statusFilter;

    @Option(names = "--severity", description = "Filter list by severity (LOW, MEDIUM, HIGH, CRITICAL).")
    private String severityFilter;

    @Option(names = {"-s", "--service"}, description = "Filter list by affected service name.")
    private String serviceFilter;

    @Option(names = {"-u", "--server-url"}, description = "ops-server base URL (default: INCIDENTOPS_SERVER_URL or http://localhost:8080).")
    private String serverUrl;

    @Option(names = {"-f", "--format"}, defaultValue = "text", description = "Output format: text or json.")
    private OutputFormat format = OutputFormat.text;

    private final PrintWriter out;
    private final PrintWriter err;
    private final ObjectMapper objectMapper;

    /**
     * Default constructor used by Picocli at runtime.
     */
    public StatusCommand() {
        this(new PrintWriter(System.out, true), new PrintWriter(System.err, true));
    }

    /**
     * Package-private constructor for unit tests with custom output streams.
     */
    StatusCommand(PrintWriter out, PrintWriter err) {
        this.out = out;
        this.err = err;
        this.objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Fetches one incident or a filtered incident list and prints it as text or JSON.
     */
    @Override
    public Integer call() {
        try {
            String targetUrl = CliDefaults.resolveServerUrl(serverUrl);
            OpsServerClient client = new OpsServerClient(objectMapper);

            if (incidentId != null && !incidentId.isBlank()) {
                JsonNode incident = client.getIncident(targetUrl, incidentId);
                if (format == OutputFormat.json) {
                    out.println(objectMapper.writeValueAsString(incident));
                } else {
                    CliFormatters.printIncident(out, incident);
                }
                return 0;
            }

            JsonNode list = client.listIncidents(targetUrl, statusFilter, severityFilter, serviceFilter);
            if (format == OutputFormat.json) {
                out.println(objectMapper.writeValueAsString(list));
                return 0;
            }

            if (!list.isArray() || list.isEmpty()) {
                out.println("No incidents found.");
                return 0;
            }
            for (JsonNode item : list) {
                JsonNode cls = item.path("classification");
                String severity = cls.path("severity").asText("-");
                String service = cls.path("affectedService").asText("-");
                String summary = cls.path("summary").asText(item.path("rawDescription").asText(""));
                if (summary.length() > 80) {
                    summary = summary.substring(0, 77) + "...";
                }
                out.printf("%s | %-10s | %-8s | %-16s | %s%n",
                        item.path("id").asText(""),
                        item.path("status").asText(""),
                        severity,
                        service,
                        summary);
            }
            return 0;
        } catch (Exception ex) {
            err.println("Error: " + ex.getMessage());
            return 1;
        }
    }
}
