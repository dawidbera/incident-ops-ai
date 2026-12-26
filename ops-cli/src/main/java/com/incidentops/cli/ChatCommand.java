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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Short Picocli subcommand chatting with the operational assistant via {@code POST /api/assistant/chat}.
 */
@Command(
        name = "chat",
        mixinStandardHelpOptions = true,
        description = "Chat with the operational AI assistant using a persistent default session."
)
public class ChatCommand implements Callable<Integer> {

    @Parameters(
            index = "0",
            arity = "1..*",
            description = "Message text (quotes optional), or '-' to read from stdin."
    )
    private List<String> messageParts;

    @Option(names = {"-S", "--session"}, description = "Session ID (default: INCIDENTOPS_SESSION_ID or cli-session).")
    private String sessionId;

    @Option(names = {"-r", "--role"}, description = "RBAC role: PUBLIC, DEV, or SRE (default: INCIDENTOPS_ROLE or PUBLIC).")
    private AccessLevel role;

    @Option(names = "--confirm", description = "Confirm a pending state-changing escalation action.")
    private boolean confirm;

    @Option(names = "--actor", description = "Operator identifier for audit trail (default: INCIDENTOPS_ACTOR or OS user).")
    private String actor;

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
    public ChatCommand() {
        this(System.in, new PrintWriter(System.out, true), new PrintWriter(System.err, true));
    }

    /**
     * Package-private constructor for unit tests with custom I/O streams.
     */
    ChatCommand(InputStream stdin, PrintWriter out, PrintWriter err) {
        this.stdin = stdin;
        this.out = out;
        this.err = err;
        this.objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Sends a chat turn to {@code ops-server} and prints reply, tool calls, citations, and confirmation hints.
     */
    @Override
    public Integer call() {
        try {
            String message = CliDefaults.resolveTextInput(messageParts, stdin);
            String targetUrl = CliDefaults.resolveServerUrl(serverUrl);
            String effectiveSession = CliDefaults.resolveSessionId(sessionId);
            AccessLevel effectiveRole = CliDefaults.resolveRole(role);
            String effectiveActor = CliDefaults.resolveActor(actor);

            JsonNode response = new OpsServerClient(objectMapper).chat(
                    targetUrl,
                    effectiveSession,
                    effectiveRole,
                    message,
                    confirm,
                    effectiveActor
            );

            if (format == OutputFormat.json) {
                out.println(objectMapper.writeValueAsString(response));
                return 0;
            }

            out.println(response.path("reply").asText(""));

            JsonNode toolCalls = response.path("toolCalls");
            if (toolCalls.isArray() && !toolCalls.isEmpty()) {
                List<String> tools = new ArrayList<>();
                toolCalls.forEach(t -> tools.add(t.asText()));
                out.println("\nTools used: " + String.join(", ", tools));
            }

            CliFormatters.printCitations(out, response.path("citations"));

            JsonNode pending = response.path("pendingConfirmation");
            if (!pending.isMissingNode() && !pending.isNull()) {
                out.printf(
                        "%nConfirmation required: action=%s, incidentId=%s, targetTeam=%s (re-run with --confirm to execute)%n",
                        pending.path("action").asText(""),
                        pending.path("incidentId").asText(""),
                        pending.path("targetTeam").asText("")
                );
            }
            return 0;
        } catch (Exception ex) {
            err.println("Error: " + ex.getMessage());
            return 1;
        }
    }
}
