package org.navneet.queuectl.cli;

import org.navneet.queuectl.Job;
import org.navneet.queuectl.JobRepository;
import org.navneet.queuectl.JobState;
import org.navneet.queuectl.WorkerFlag;
import picocli.CommandLine.Command;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Command(name = "status", description = "Show summary of all job states & active workers")
public class StatusCommand implements Runnable {

    @Override
    public void run() {
        JobRepository repository = new JobRepository();
        List<Job> jobs = repository.findAll();

        Map<JobState, Integer> counts = new EnumMap<>(JobState.class);
        for (JobState state : JobState.values()) counts.put(state, 0);
        for (Job job : jobs) counts.merge(job.getState(), 1, Integer::sum);

        System.out.println("==================================");
        System.out.println("Queue Status");
        System.out.println("==================================");
        for (JobState state : JobState.values()) {
            System.out.printf("%-12s: %d%n", state.name(), counts.get(state));
        }
        System.out.println("----------------------------------");
        System.out.println("Total jobs  : " + jobs.size());
        System.out.println("Workers     : " + (WorkerFlag.exists() ? "RUNNING" : "NOT RUNNING"));
        System.out.println("==================================");
    }
}
