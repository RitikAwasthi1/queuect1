package org.ritik.queuectl.cli;

import org.ritik.queuectl.ConfigRepository;
import picocli.CommandLine.Command;

@Command(
        name = "config",
        description = "View and update queue configuration",
        subcommands = {
                ConfigSetCommand.class,
                ConfigGetCommand.class,
                ConfigListCommand.class
        }
)
public class ConfigCommand implements Runnable {

    @Override
    public void run() {
        System.out.println("Use a config subcommand: set, get, or list");
    }
}
