package com.incidentops.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.util.concurrent.Callable;

/**
 * Root Picocli entrypoint for the IncidentOps developer CLI.
 */
@Command(
        name = "ops-cli",
        mixinStandardHelpOptions = true,
        version = "0.1.0",
        description = "IncidentOps AI developer CLI for log analysis and incident submission.",
        subcommands = {
                AnalyzeLogCommand.class
        }
)
public class IncidentOpsCli implements Callable<Integer> {

    /**
     * CLI process entrypoint delegating execution to Picocli.
     */
    public static void main(String[] args) {
        int exitCode = new CommandLine(new IncidentOpsCli()).execute(args);
        System.exit(exitCode);
    }

    /**
     * Prints usage help when {@code ops-cli} is invoked without a subcommand.
     */
    @Override
    public Integer call() {
        CommandLine.usage(this, System.out);
        return 0;
    }
}
