package org.navneet.queuectl.cli;

import org.navneet.queuectl.ConfigRepository;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.util.Set;

@Command(name = "set", description = "Set a configuration value, e.g. 'config set max-retries 3'")
public class ConfigSetCommand implements Runnable {

    private static final Set<String> NUMERIC_KEYS = Set.of("max-retries", "backoff-base");

    @Parameters(index = "0", description = "Configuration key (e.g. max-retries, backoff-base)")
    private String key;

    @Parameters(index = "1", description = "Configuration value")
    private String value;

    @Override
    public void run() {
        if (key == null || key.isBlank()) {
            System.err.println("Error: key is required.");
            return;
        }

        if (NUMERIC_KEYS.contains(key)) {
            try {
                Integer.parseInt(value);
            } catch (NumberFormatException e) {
                System.err.println("Error: '" + key + "' must be an integer value.");
                return;
            }
        }

        new ConfigRepository().set(key, value);
        System.out.println("Config updated: " + key + " = " + value);
    }
}
