package org.ritik.queuectl.cli;

import org.ritik.queuectl.Job;
import org.ritik.queuectl.JobRepository;
import org.ritik.queuectl.JobState;
import org.ritik.queuectl.JobTablePrinter;
import picocli.CommandLine.Command;

import java.util.List;

@Command(
        name = "list",
        description = "List dead letter queue jobs"
)
public class DlqListCommand implements Runnable {

    @Override
    public void run() {
        JobRepository repository = new JobRepository();
        List<Job> jobs = repository.findByState(JobState.DEAD);
        JobTablePrinter.print(jobs);
    }
}
