package org.navneet.queuectl.cli;

import org.navneet.queuectl.ConfigRepository;
import picocli.CommandLine.Command;

import java.util.LinkedHashMap;
import java.util.Map;

@Command(name = "list", description = "List all configuration values (including defaults)")
public class ConfigListCommand implements Runnable {

    @Override
    public void run() {
        ConfigRepository repo = new ConfigRepository();

        Map<String, String> defaults = new LinkedHashMap<>();
        defaults.put("max-retries", "3");
        defaults.put("backoff-base", "2");

        System.out.printf("%-14s %-10s %s%n", "KEY", "VALUE", "SOURCE");
        System.out.println("-".repeat(40));
        for (Map.Entry<String, String> entry : defaults.entrySet()) {
            String stored = repo.get(entry.getKey(), null);
            String value = stored != null ? stored : entry.getValue();
            String source = stored != null ? "configured" : "default";
            System.out.printf("%-14s %-10s %s%n", entry.getKey(), value, source);
        }
    }
}
