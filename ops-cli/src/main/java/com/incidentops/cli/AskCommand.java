package com.incidentops.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.incidentops.ai.rag.AccessLevel;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.InputStream;
import java.io.PrintWriter;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Short Picocli subcommand querying runbook RAG via {@code POST /api/rag/query}
 * with sensible defaults from flags or {@code INCIDENTOPS_*} environment variables.
 */
@Command(
        name = "ask",
        mixinStandardHelpOptions = true,
        description = "Ask indexed runbooks a question with minimal flags."
)
public class AskCommand implements Callable<Integer> {

    @Parameters(
            index = "0",
            arity = "1..*",
            description = "Question text (quotes optional), or '-' to read from stdin."
    )
    private List<String> questionParts;

    @Option(names = {"-s", "--service"}, description = "Optional service name filter.")
    private String serviceName;

    @Option(names = {"-r", "--role"}, description = "RBAC role: PUBLIC, DEV, or SRE (default: INCIDENTOPS_ROLE or PUBLIC).")
    private AccessLevel role;

    @Option(names = {"-k", "--top-k"}, defaultValue = "4", description = "Number of runbook chunks to retrieve (1-20).")
    private int topK = 4;

    @Option(names = {"-u", "--server-url"}, description = "ops-server base URL (default: INCIDENTOPS_SERVER_URL or http://localhost:8080).")
    private String serverUrl;

    @Option(names = {"-f", "--format"}, defaultValue = "text", description = "Output format: text or json.")
    private OutputFormat format = OutputFormat.text;

    private final InputStream stdin;
    private final PrintWriter out;
    private final PrintWriter err;
    private final ObjectMapper objectMapper;

    /**
     * Default constructor used by Picocli at runtime.
     */
    public AskCommand() {
        this(System.in, new PrintWriter(System.out, true), new PrintWriter(System.err, true));
    }

    /**
     * Package-private constructor for unit tests with custom I/O streams.
     */
    AskCommand(InputStream stdin, PrintWriter out, PrintWriter err) {
        this.stdin = stdin;
        this.out = out;
        this.err = err;
        this.objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Sends the RAG query to {@code ops-server} and prints either formatted text with citations or JSON.
     */
    @Override
    public Integer call() {
        try {
            String question = CliDefaults.resolveTextInput(questionParts, stdin);
            String targetUrl = CliDefaults.resolveServerUrl(serverUrl);
            AccessLevel effectiveRole = CliDefaults.resolveRole(role);

            JsonNode response = new OpsServerClient(objectMapper)
                    .queryRag(targetUrl, question, serviceName, effectiveRole, topK);

            if (format == OutputFormat.json) {
                out.println(objectMapper.writeValueAsString(response));
                return 0;
            }

            out.println(response.path("answer").asText(""));
            CliFormatters.printCitations(out, response.path("citations"));
            return 0;
        } catch (Exception ex) {
            err.println("Error: " + ex.getMessage());
            return 1;
        }
    }
}
