package org.navneet.queuectl.cli;

import org.navneet.queuectl.ConfigRepository;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "get", description = "Get a configuration value")
public class ConfigGetCommand implements Runnable {

    @Parameters(index = "0", description = "Configuration key")
    private String key;

    @Override
    public void run() {
        String value = new ConfigRepository().get(key, null);
        if (value == null) {
            System.out.println(key + " is not set.");
        } else {
            System.out.println(key + " = " + value);
        }
    }
}
