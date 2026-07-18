package org.navneet.queuectl;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class Database {

    // Can be overridden with -Dqueuectl.db=/path/to/file.db for testing/isolation.
    private static final String url =
            "jdbc:sqlite:" + System.getProperty("queuectl.db", "queuectl.db");

    public static Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (Statement statement = connection.createStatement()) {
            // Reduces "database is locked" errors when multiple worker
            // threads/processes hit the same SQLite file concurrently.
            statement.execute("PRAGMA busy_timeout = 5000;");
            statement.execute("PRAGMA journal_mode = WAL;");
        } catch (SQLException ignored) {
            // Non-fatal if pragmas aren't supported in some environment.
        }
        return connection;
    }

    public static void createTable() {

        String jobsTable = """
                CREATE TABLE IF NOT EXISTS jobs (
                    id TEXT PRIMARY KEY,
                    command TEXT NOT NULL,
                    state TEXT NOT NULL,
                    attempts INTEGER NOT NULL,
                    maxRetries INTEGER NOT NULL,
                    createdAt TEXT NOT NULL,
                    updatedAt TEXT NOT NULL,
                    next_run_at TEXT,
                    claimed_by TEXT
                );
                """;

        String configTable = """
                CREATE TABLE IF NOT EXISTS config (
                    key TEXT PRIMARY KEY,
                    value TEXT
                );
                """;

        try (
                Connection connection = getConnection();
                Statement statement = connection.createStatement()
        ) {
            // Create jobs table
            statement.execute(jobsTable);

            // Create config table
            statement.execute(configTable);

        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }
}
