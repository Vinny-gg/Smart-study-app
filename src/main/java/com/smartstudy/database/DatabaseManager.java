package com.smartstudy.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    private final String jdbcUrl;

    public DatabaseManager() {
        this(defaultDatabasePath());
    }

    public DatabaseManager(Path databasePath) {
        this.jdbcUrl = "jdbc:sqlite:" + databasePath.toAbsolutePath();
    }

    public Connection getConnection() throws SQLException {
        Path databasePath = Path.of(jdbcUrl.substring("jdbc:sqlite:".length()));
        try {
            Files.createDirectories(databasePath.getParent());
        } catch (IOException exception) {
            throw new SQLException("Could not create the database directory: " + databasePath.getParent(), exception);
        }
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static Path defaultDatabasePath() {
        String configuredPath = System.getenv("SMART_STUDY_DB_PATH");
        return configuredPath == null || configuredPath.isBlank()
                ? Path.of("smartstudy.db")
                : Path.of(configuredPath);
    }

    public void initialize() throws SQLException {
        try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS study_sets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        title TEXT NOT NULL CHECK(length(trim(title)) > 0),
                        description TEXT NOT NULL DEFAULT '',
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS flashcards (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        set_id INTEGER NOT NULL,
                        front TEXT NOT NULL CHECK(length(trim(front)) > 0),
                        back TEXT NOT NULL CHECK(length(trim(back)) > 0),
                        status TEXT NOT NULL DEFAULT 'NEEDS_REVIEW'
                            CHECK(status IN ('KNOWN', 'NEEDS_REVIEW')),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY(set_id) REFERENCES study_sets(id) ON DELETE CASCADE
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS quiz_attempts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        set_id INTEGER NOT NULL,
                        score INTEGER NOT NULL CHECK(score >= 0),
                        total_questions INTEGER NOT NULL CHECK(total_questions > 0),
                        percentage REAL NOT NULL,
                        completed_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY(set_id) REFERENCES study_sets(id) ON DELETE CASCADE
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS study_progress (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        set_id INTEGER NOT NULL UNIQUE,
                        flashcards_known INTEGER NOT NULL DEFAULT 0,
                        flashcards_needs_review INTEGER NOT NULL DEFAULT 0,
                        last_studied_at TEXT,
                        FOREIGN KEY(set_id) REFERENCES study_sets(id) ON DELETE CASCADE
                    )
                    """);
        }
    }
}
