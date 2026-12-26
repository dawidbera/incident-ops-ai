package com.incidentops.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayInputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class AnalyzeLogCommandTest {

    private static ChatModel stubChatModel() {
        return new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                return ChatResponse.builder()
                        .aiMessage(AiMessage.from("""
                                {
                                  "rootCause": "NullPointerException in PaymentService when gateway config is missing.",
                                  "suspectedClass": "com.incidentops.payments.PaymentService",
                                  "suggestedFix": "Validate gateway URL on startup.",
                                  "suggestedJunitTest": "@Test void throwsOnMissingGatewayConfig() { ... }"
                                }
                                """))
                        .build();
            }
        };
    }

    @Test
    void analyzesLogFileAndOutputsJson(@TempDir Path tempDir) throws Exception {
        Path logFile = tempDir.resolve("app.log");
        Files.writeString(logFile, "ERROR PaymentService\njava.lang.NullPointerException: gatewayUrl is null");

        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        AnalyzeLogCommand command = new AnalyzeLogCommand(
                AnalyzeLogCommandTest::stubChatModel,
                new ByteArrayInputStream(new byte[0]),
                new PrintWriter(out),
                new PrintWriter(err)
        );

        int exitCode = new CommandLine(command).execute(
                logFile.toString(),
                "--service", "payments-service",
                "--format", "json"
        );

        assertThat(exitCode).isZero();
        assertThat(err.toString()).isEmpty();
        assertThat(out.toString()).contains("\"suspectedClass\" : \"com.incidentops.payments.PaymentService\"");
    }

    @Test
    void readsStdinFormatsTextAndSubmitsToServer() throws Exception {
        AtomicReference<String> receivedBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/incidents", exchange -> {
            byte[] bytes = exchange.getRequestBody().readAllBytes();
            receivedBody.set(new String(bytes, StandardCharsets.UTF_8));
            byte[] resp = "{\"id\":\"11111111-1111-1111-1111-111111111111\",\"status\":\"PENDING\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(202, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();

        try {
            String stdinLog = "ERROR PaymentService\njava.lang.NullPointerException: gatewayUrl is null";
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            AnalyzeLogCommand command = new AnalyzeLogCommand(
                    AnalyzeLogCommandTest::stubChatModel,
                    new ByteArrayInputStream(stdinLog.getBytes(StandardCharsets.UTF_8)),
                    new PrintWriter(out),
                    new PrintWriter(err)
            );

            int exitCode = new CommandLine(command).execute(
                    "-",
                    "--service", "payments-service",
                    "--submit",
                    "--server-url", "http://localhost:" + server.getAddress().getPort(),
                    "--reporter", "dev@example.com"
            );

            assertThat(exitCode).isZero();
            assertThat(out.toString()).contains("Root Cause:");
            assertThat(out.toString()).contains("Submitted to ops-server:");
            JsonNode submitted = new ObjectMapper().readTree(receivedBody.get());
            assertThat(submitted.get("source").asText()).isEqualTo("CLI");
            assertThat(submitted.get("reporter").asText()).isEqualTo("dev@example.com");
        } finally {
            server.stop(0);
        }
    }
}
