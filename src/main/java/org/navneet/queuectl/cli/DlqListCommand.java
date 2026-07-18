package org.navneet.queuectl.cli;

import org.navneet.queuectl.Job;
import org.navneet.queuectl.JobRepository;
import org.navneet.queuectl.JobState;
import org.navneet.queuectl.JobTablePrinter;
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
