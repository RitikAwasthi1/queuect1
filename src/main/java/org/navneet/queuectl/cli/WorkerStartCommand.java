package org.navneet.queuectl.cli;

import org.navneet.queuectl.JobRepository;
import org.navneet.queuectl.WorkerFlag;
import org.navneet.queuectl.WorkerManager;
import org.navneet.queuectl.WorkerStopFlag;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.concurrent.atomic.AtomicBoolean;

@Command(
        name = "start",
        description = "Start one or more worker processes (runs in the foreground until stopped)"
)
public class WorkerStartCommand implements Runnable {

    @Option(names = {"--count", "-c"}, description = "Number of worker threads to start (default: 1)", defaultValue = "1")
    private int count;

    @Override
    public void run() {

        if (count < 1) {
            System.err.println("Error: --count must be at least 1");
            return;
        }

        if (WorkerFlag.exists()) {
            System.out.println("Workers appear to already be running (worker.flag present).");
            System.out.println("If no workers are actually running, delete the 'worker.flag' file and try again.");
            return;
        }

        // Clear any stale stop request from a previous run.
        WorkerStopFlag.remove();
        WorkerFlag.create();

        JobRepository repository = new JobRepository();
        WorkerManager manager = new WorkerManager(count, repository);
        manager.start();

        AtomicBoolean stopped = new AtomicBoolean(false);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (stopped.compareAndSet(false, true)) {
                manager.stop();
                WorkerFlag.remove();
                WorkerStopFlag.remove();
            }
        }));

        System.out.println("Workers running with count = " + count + ".");
        System.out.println("Press Ctrl+C, or run 'queuectl worker stop' from another terminal, to shut down gracefully.");

        try {
            while (!WorkerStopFlag.exists()) {
                Thread.sleep(500);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        if (stopped.compareAndSet(false, true)) {
            manager.stop();
            WorkerFlag.remove();
            WorkerStopFlag.remove();
        }
    }
}
