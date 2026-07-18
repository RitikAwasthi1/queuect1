package org.navneet.queuectl.cli;

import org.navneet.queuectl.Job;
import org.navneet.queuectl.JobRepository;
import org.navneet.queuectl.JobState;
import org.navneet.queuectl.JobTablePrinter;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.List;

@Command(name = "list", description = "List jobs in the queue")
public class ListCommand implements Runnable {

    @Option(names = {"--state", "-s"}, description =
            "Filter by job state: pending, processing, completed, failed, dead")
    private String state;

    @Override
    public void run() {
        JobRepository repository = new JobRepository();
        List<Job> jobs;

        if (state != null && !state.isBlank()) {
            JobState parsed;
            try {
                parsed = JobState.valueOf(state.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                System.err.println("Error: invalid state '" + state +
                        "'. Valid values: pending, processing, completed, failed, dead");
                return;
            }
            jobs = repository.findByState(parsed);
        } else {
            jobs = repository.findAll();
        }

        JobTablePrinter.print(jobs);
    }
}
