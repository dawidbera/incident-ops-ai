package com.incidentops.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.ByteArrayInputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ShortCommandsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void askCommandSendsRagQueryAndPrintsAnswerWithCitations() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/rag/query", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = """
                    {
                      "answer": "Inspect pg_stat_activity and increase leakDetectionThreshold.",
                      "citations": [
                        {
                          "documentId": "f1a2b3c4-1111-2222-3333-444455556666",
                          "title": "Orders DB Pool Runbook",
                          "sourcePath": "runbooks/orders-db.md",
                          "chunkIndex": 0,
                          "excerpt": "Inspect pg_stat_activity...",
                          "score": 0.91
                        }
                      ]
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();

        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            AskCommand command = new AskCommand(
                    new ByteArrayInputStream(new byte[0]),
                    new PrintWriter(out),
                    new PrintWriter(err)
            );

            int exitCode = new CommandLine(command).execute(
                    "-u", "http://localhost:" + server.getAddress().getPort(),
                    "--service", "orders-service",
                    "--role", "DEV",
                    "How", "do", "I", "fix", "HikariCP?"
            );

            assertThat(exitCode).isZero();
            assertThat(err.toString()).isEmpty();
            assertThat(out.toString()).contains("Inspect pg_stat_activity");
            assertThat(out.toString()).contains("Orders DB Pool Runbook (runbooks/orders-db.md#0, score=0.91)");

            JsonNode sent = MAPPER.readTree(requestBody.get());
            assertThat(sent.get("question").asText()).isEqualTo("How do I fix HikariCP?");
            assertThat(sent.get("serviceName").asText()).isEqualTo("orders-service");
            assertThat(sent.get("role").asText()).isEqualTo("DEV");
            assertThat(sent.get("topK").asInt()).isEqualTo(4);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void chatCommandUsesDefaultSessionAndPrintsConfirmationHint() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/assistant/chat", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = """
                    {
                      "sessionId": "cli-session",
                      "reply": "Escalating requires confirmation.",
                      "toolCalls": ["listRecentIncidents", "escalateIncident"],
                      "pendingConfirmation": {
                        "action": "ESCALATE_INCIDENT",
                        "incidentId": "b6d9f1a2-4c3b-4c7e-9b2a-1e2f3a4b5c6d",
                        "targetTeam": "dba-oncall"
                      },
                      "citations": []
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();

        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            ChatCommand command = new ChatCommand(
                    new ByteArrayInputStream(new byte[0]),
                    new PrintWriter(out),
                    new PrintWriter(err)
            );

            int exitCode = new CommandLine(command).execute(
                    "-u", "http://localhost:" + server.getAddress().getPort(),
                    "Escalate the DB incident"
            );

            assertThat(exitCode).isZero();
            assertThat(err.toString()).isEmpty();
            assertThat(out.toString()).contains("Escalating requires confirmation.");
            assertThat(out.toString()).contains("Tools used: listRecentIncidents, escalateIncident");
            assertThat(out.toString()).contains("re-run with --confirm to execute");

            JsonNode sent = MAPPER.readTree(requestBody.get());
            assertThat(sent.get("sessionId").asText()).isEqualTo("cli-session");
            assertThat(sent.get("confirmedAction").asBoolean()).isFalse();
            assertThat(sent.get("message").asText()).isEqualTo("Escalate the DB incident");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportCommandSubmitsFromStdinAndPollsWhenWaitEnabled() throws Exception {
        AtomicInteger getCalls = new AtomicInteger();
        AtomicReference<String> postBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/incidents", exchange -> {
            if ("POST".equals(exchange.getRequestMethod())) {
                postBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] resp = """
                        {"id":"11111111-1111-1111-1111-111111111111","status":"PENDING"}
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(202, resp.length);
                exchange.getResponseBody().write(resp);
            } else {
                int attempt = getCalls.incrementAndGet();
                String body = attempt == 1
                        ? "{\"id\":\"11111111-1111-1111-1111-111111111111\",\"status\":\"PENDING\"}"
                        : """
                          {
                            "id": "11111111-1111-1111-1111-111111111111",
                            "status": "CLASSIFIED",
                            "reporter": "alice@example.com",
                            "classification": {
                              "category": "DATABASE",
                              "severity": "HIGH",
                              "affectedService": "orders-service",
                              "summary": "Connection pool exhaustion.",
                              "suggestedTags": ["hikaricp", "postgres"]
                            }
                          }
                          """;
                byte[] resp = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, resp.length);
                exchange.getResponseBody().write(resp);
            }
            exchange.close();
        });
        server.start();

        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            ReportCommand command = new ReportCommand(
                    new ByteArrayInputStream("HikariPool-1 timeout".getBytes(StandardCharsets.UTF_8)),
                    new PrintWriter(out),
                    new PrintWriter(err),
                    10L
            );

            int exitCode = new CommandLine(command).execute(
                    "-u", "http://localhost:" + server.getAddress().getPort(),
                    "--reporter", "alice@example.com",
                    "--wait",
                    "-"
            );

            assertThat(exitCode).isZero();
            assertThat(err.toString()).isEmpty();
            assertThat(getCalls.get()).isEqualTo(2);
            assertThat(out.toString()).contains("Status:   CLASSIFIED");
            assertThat(out.toString()).contains("Severity: HIGH");
            assertThat(out.toString()).contains("Tags:     hikaricp, postgres");

            JsonNode sent = MAPPER.readTree(postBody.get());
            assertThat(sent.get("rawDescription").asText()).isEqualTo("HikariPool-1 timeout");
            assertThat(sent.get("source").asText()).isEqualTo("CLI");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void statusCommandListsIncidentsAndHandlesProblemDetailErrors() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/incidents", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/api/incidents/missing".equals(path)) {
                byte[] resp = """
                        {"title":"Resource Not Found","status":404,"detail":"Incident missing not found"}
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, resp.length);
                exchange.getResponseBody().write(resp);
            } else {
                byte[] resp = """
                        [
                          {
                            "id": "11111111-1111-1111-1111-111111111111",
                            "status": "CLASSIFIED",
                            "classification": {
                              "severity": "HIGH",
                              "affectedService": "orders-service",
                              "summary": "DB pool exhausted"
                            }
                          }
                        ]
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, resp.length);
                exchange.getResponseBody().write(resp);
            }
            exchange.close();
        });
        server.start();

        try {
            StringWriter listOut = new StringWriter();
            StringWriter listErr = new StringWriter();
            int listExit = new CommandLine(new StatusCommand(new PrintWriter(listOut), new PrintWriter(listErr)))
                    .execute("-u", "http://localhost:" + server.getAddress().getPort(), "--service", "orders-service");

            assertThat(listExit).isZero();
            assertThat(listOut.toString()).contains("CLASSIFIED", "HIGH", "orders-service", "DB pool exhausted");

            StringWriter errOut = new StringWriter();
            StringWriter errErr = new StringWriter();
            int errExit = new CommandLine(new StatusCommand(new PrintWriter(errOut), new PrintWriter(errErr)))
                    .execute("-u", "http://localhost:" + server.getAddress().getPort(), "missing");

            assertThat(errExit).isEqualTo(1);
            assertThat(errErr.toString()).contains("HTTP 404 (Resource Not Found): Incident missing not found");
        } finally {
            server.stop(0);
        }
    }
}
