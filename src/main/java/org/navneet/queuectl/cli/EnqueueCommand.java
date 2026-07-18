package org.navneet.queuectl.cli;

import org.navneet.queuectl.ConfigRepository;
import org.navneet.queuectl.Job;
import org.navneet.queuectl.JobRepository;
import org.navneet.queuectl.JsonUtil;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.util.Map;

@Command(name = "enqueue", description = "Add a new job to the queue")
public class EnqueueCommand implements Runnable {

    @Parameters(index = "0", description =
            "Job JSON payload, e.g. '{\"id\":\"job1\",\"command\":\"echo hi\"}'. " +
                    "'id' and 'max_retries' are optional.")
    private String json;

    @Override
    public void run() {
        Map<String, String> fields;

        try {
            fields = JsonUtil.parseFlatObject(json);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: invalid JSON payload - " + e.getMessage());
            return;
        }

        String command = fields.get("command");
        if (command == null || command.isBlank()) {
            System.err.println("Error: 'command' field is required.");
            return;
        }

        String id = fields.get("id");
        JobRepository jobRepository = new JobRepository();

        if (id != null && !id.isBlank() && jobRepository.findById(id).isPresent()) {
            System.err.println("Error: a job with id '" + id + "' already exists.");
            return;
        }

        ConfigRepository configRepository = new ConfigRepository();
        int defaultMaxRetries = parseIntOrDefault(configRepository.get("max-retries", "3"), 3);

        int maxRetries = defaultMaxRetries;
        if (fields.get("max_retries") != null) {
            try {
                maxRetries = Integer.parseInt(fields.get("max_retries"));
            } catch (NumberFormatException e) {
                System.err.println("Error: 'max_retries' must be an integer.");
                return;
            }
        }

        Job job = new Job(command, maxRetries);
        if (id != null && !id.isBlank()) {
            job.setId(id);
        }

        jobRepository.insert(job);

        System.out.println("Job enqueued successfully.");
        System.out.println("ID         : " + job.getId());
        System.out.println("Command    : " + job.getCommand());
        System.out.println("Max Retries: " + job.getMaxRetries());
    }

    private int parseIntOrDefault(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
