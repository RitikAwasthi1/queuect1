package org.navneet.queuectl;

import java.util.List;

public class JobTablePrinter {

    public static void print(List<Job> jobs) {
        if (jobs.isEmpty()) {
            System.out.println("No jobs found.");
            return;
        }

        System.out.printf("%-36s %-11s %-9s %-30s %-25s%n",
                "ID", "STATE", "ATTEMPTS", "COMMAND", "UPDATED AT");
        System.out.println("-".repeat(115));

        for (Job job : jobs) {
            String command = job.getCommand();
            if (command != null && command.length() > 28) {
                command = command.substring(0, 25) + "...";
            }

            System.out.printf("%-36s %-11s %-9s %-30s %-25s%n",
                    job.getId(),
                    job.getState(),
                    job.getAttempts() + "/" + job.getMaxRetries(),
                    command,
                    job.getUpdatedAt());
        }

        System.out.println("-".repeat(115));
        System.out.println("Total: " + jobs.size());
    }
}
