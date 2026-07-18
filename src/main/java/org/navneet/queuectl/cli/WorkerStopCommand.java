package org.navneet.queuectl.cli;

import org.navneet.queuectl.WorkerFlag;
import org.navneet.queuectl.WorkerStopFlag;
import picocli.CommandLine.Command;

@Command(
        name = "stop",
        description = "Stop running workers gracefully"
)
public class WorkerStopCommand implements Runnable {

    @Override
    public void run() {
        if (!WorkerFlag.exists()) {
            System.out.println("No running workers detected.");
            return;
        }

        WorkerStopFlag.create();
        System.out.println("Stop signal sent. The running worker process will finish in-flight jobs and shut down.");
    }
}
