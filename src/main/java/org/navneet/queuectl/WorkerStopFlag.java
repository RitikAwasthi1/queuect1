package org.navneet.queuectl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Companion to WorkerFlag. "queuectl worker start" runs in the foreground of
 * one terminal and polls for this file's existence. "queuectl worker stop",
 * run from a different terminal, creates it to request a graceful shutdown.
 */
public class WorkerStopFlag {

    private static final Path FLAG_PATH = Path.of(
            System.getProperty("queuectl.stopFlag", "worker.stop"));

    public static void create() {
        try {
            if (!Files.exists(FLAG_PATH)) {
                Files.createFile(FLAG_PATH);
            }
        } catch (IOException e) {
            throw new RuntimeException("Unable to create worker stop flag.", e);
        }
    }

    public static void remove() {
        try {
            Files.deleteIfExists(FLAG_PATH);
        } catch (IOException e) {
            throw new RuntimeException("Unable to remove worker stop flag.", e);
        }
    }

    public static boolean exists() {
        return Files.exists(FLAG_PATH);
    }
}
