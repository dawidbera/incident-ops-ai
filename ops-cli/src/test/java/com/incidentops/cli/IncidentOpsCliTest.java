package com.incidentops.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;

class IncidentOpsCliTest {

    @Test
    void printsHelpWithAllShortSubcommands() {
        StringWriter out = new StringWriter();
        CommandLine cmd = new CommandLine(new IncidentOpsCli());
        cmd.setOut(new PrintWriter(out));

        int exitCode = cmd.execute("--help");

        assertThat(exitCode).isZero();
        assertThat(out.toString()).contains("analyze-log", "ask", "chat", "report", "status");
    }
}
