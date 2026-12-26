package com.incidentops.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.incidentops.ai.cli.LogAnalyzerService;
import com.incidentops.ai.cli.LogDiagnosis;
import com.incidentops.ai.config.AiModelFactory;
import com.incidentops.ai.config.AiProviderConfig;
import dev.langchain4j.model.chat.ChatModel;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

/**
 * Picocli subcommand analyzing Java log files or {@code stdin} via {@code ai-core}
 * and optionally submitting an incident report to {@code ops-server}.
 */
@Command(
        name = "analyze-log",
        mixinStandardHelpOptions = true,
        description = "Analyze a Java application log or stack trace and suggest a root-cause fix."
)
public class AnalyzeLogCommand implements Callable<Integer> {

    public enum OutputFormat {
        text,
        json
    }

    @Parameters(index = "0", description = "Path to log file, or '-' to read from stdin.")
    private String inputPath;

    @Option(names = "--service", description = "Optional service name context.")
    private String serviceName;

    @Option(names = "--format", defaultValue = "text", description = "Output format: text or json.")
    private OutputFormat format = OutputFormat.text;

    @Option(names = "--submit", description = "Submit the diagnosed incident to ops-server.")
    private boolean submit;

    @Option(names = "--server-url", defaultValue = "http://localhost:8080", description = "ops-server base URL.")
    private String serverUrl = "http://localhost:8080";

    @Option(names = "--reporter", defaultValue = "cli-user@localhost", description = "Reporter email/identifier.")
    private String reporter = "cli-user@localhost";

    @Option(names = "--ollama-url", description = "Override Ollama base URL (default: http://localhost:11434).")
    private String ollamaUrl;

    @Option(names = "--model", description = "Override chat model name (default: qwen2.5:3b).")
    private String modelName;

    private final Supplier<ChatModel> chatModelSupplier;
    private final InputStream stdin;
    private final PrintWriter out;
    private final PrintWriter err;
    private final ObjectMapper objectMapper;

    /**
     * Default constructor used by Picocli at runtime.
     */
    public AnalyzeLogCommand() {
        this.chatModelSupplier = null;
        this.stdin = System.in;
        this.out = new PrintWriter(System.out, true);
        this.err = new PrintWriter(System.err, true);
        this.objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Package-private constructor for deterministic unit testing with a stub {@link ChatModel}.
     */
    AnalyzeLogCommand(
            Supplier<ChatModel> chatModelSupplier,
            InputStream stdin,
            PrintWriter out,
            PrintWriter err
    ) {
        this.chatModelSupplier = chatModelSupplier;
        this.stdin = stdin;
        this.out = out;
        this.err = err;
        this.objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Executes log analysis and optional incident submission; returns {@code 0} on success or {@code 1} on error.
     */
    @Override
    public Integer call() {
        try {
            String rawLog = readInput();
            ChatModel chatModel = resolveChatModel();
            Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
            LogAnalyzerService analyzerService = new LogAnalyzerService(chatModel, validator);

            LogDiagnosis diagnosis = analyzerService.analyzeLog(rawLog, serviceName);
            printDiagnosis(diagnosis);

            if (submit) {
                String description = formatIncidentDescription(diagnosis, rawLog);
                String response = new IncidentSubmitClient(objectMapper)
                        .submit(serverUrl, reporter, description);
                out.println("\nSubmitted to ops-server: " + response);
            }
            return 0;
        } catch (Exception ex) {
            err.println("Error: " + ex.getMessage());
            return 1;
        }
    }

    /**
     * Reads log text from {@code stdin} when {@code inputPath} is {@code "-"}, otherwise from disk.
     */
    private String readInput() throws IOException {
        if ("-".equals(inputPath)) {
            return new String(stdin.readAllBytes(), StandardCharsets.UTF_8);
        }
        return Files.readString(Path.of(inputPath), StandardCharsets.UTF_8);
    }

    /**
     * Resolves the {@link ChatModel} from test overrides, CLI flags, or {@code INCIDENTOPS_AI_*} env vars.
     */
    private ChatModel resolveChatModel() {
        if (chatModelSupplier != null) {
            return chatModelSupplier.get();
        }
        String providerEnv = System.getenv("INCIDENTOPS_AI_PROVIDER");
        AiProviderConfig.Provider provider = "OPENAI".equalsIgnoreCase(providerEnv)
                ? AiProviderConfig.Provider.OPENAI
                : AiProviderConfig.Provider.OLLAMA;
        String baseUrl = ollamaUrl != null ? ollamaUrl : System.getenv("INCIDENTOPS_AI_BASE_URL");
        String model = modelName != null ? modelName : System.getenv("INCIDENTOPS_AI_CHAT_MODEL");
        String apiKey = System.getenv("INCIDENTOPS_AI_API_KEY");

        AiProviderConfig config = new AiProviderConfig(
                provider,
                baseUrl,
                apiKey,
                model,
                null,
                0.2,
                Duration.ofSeconds(90)
        );
        return AiModelFactory.createChatModel(config);
    }

    /**
     * Formats and writes the structured diagnosis to stdout as plain text or indented JSON.
     */
    private void printDiagnosis(LogDiagnosis diagnosis) throws IOException {
        if (format == OutputFormat.json) {
            out.println(objectMapper.writeValueAsString(diagnosis));
            return;
        }
        out.println("Root Cause:      " + diagnosis.rootCause());
        out.println("Suspected Class: " + diagnosis.suspectedClass());
        out.println("Suggested Fix:   " + diagnosis.suggestedFix());
        out.println("JUnit Test Idea: " + diagnosis.suggestedJunitTest());
    }

    /**
     * Builds a bounded incident description combining diagnosis summary and log excerpt.
     */
    private String formatIncidentDescription(LogDiagnosis diagnosis, String rawLog) {
        String serviceLabel = (serviceName == null || serviceName.isBlank()) ? "unknown-service" : serviceName;
        String excerpt = rawLog.length() > 1500 ? rawLog.substring(0, 1500) : rawLog;
        return "Service: " + serviceLabel
                + "\nRoot Cause: " + diagnosis.rootCause()
                + "\nSuspected Class: " + diagnosis.suspectedClass()
                + "\nSuggested Fix: " + diagnosis.suggestedFix()
                + "\n\nLog Excerpt:\n" + excerpt;
    }
}
