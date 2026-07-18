package org.navneet.queuectl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A simple file-based marker used to signal, across separate CLI invocations
 * (separate JVM processes), that a "queuectl worker start" process is
 * currently running in some terminal. "queuectl status" and
 * "queuectl worker stop" both read this to know whether workers are active.
 */
public class WorkerFlag {

    private static final Path FLAG_PATH = Path.of(
            System.getProperty("queuectl.workerFlag", "worker.flag"));

    public static void create() {
        try {
            if (!Files.exists(FLAG_PATH)) {
                Files.createFile(FLAG_PATH);
            }
        } catch (IOException e) {
            throw new RuntimeException("Unable to create worker flag.", e);
        }
    }

    public static void remove() {
        try {
            Files.deleteIfExists(FLAG_PATH);
        } catch (IOException e) {
            throw new RuntimeException("Unable to remove worker flag.", e);
        }
    }

    public static boolean exists() {
        return Files.exists(FLAG_PATH);
    }
}
