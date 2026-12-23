package com.incidentops.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import static org.assertj.core.api.Assertions.assertThat;

class IncidentOpsCliTest {

    @Test
    void printsHelpSuccessfully() {
        int exitCode = new CommandLine(new IncidentOpsCli()).execute("--help");
        assertThat(exitCode).isZero();
    }
}
