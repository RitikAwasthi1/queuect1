package org.navneet.queuectl;

import org.navneet.queuectl.cli.*;
import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(
        name = "queuectl",
        description = "A CLI-based background job queue with retries, backoff, and a dead letter queue.",
        mixinStandardHelpOptions = true,
        version = "queuectl 1.0.0",
        subcommands = {
                EnqueueCommand.class,
                WorkerCommand.class,
                StatusCommand.class,
                ListCommand.class,
                DlqCommand.class,
                ConfigCommand.class
        }
)
public class Main implements Runnable {

    public static void main(String[] args) {
        Database.createTable();
        int exitCode = new CommandLine(new Main()).execute(args);
        System.exit(exitCode);
    }

    @Override
    public void run() {
        System.out.println("Use --help to see available commands.");
    }
}
