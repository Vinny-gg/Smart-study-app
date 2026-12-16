package com.smartstudy.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public class DatabaseManager {
    private static final String BUILT_IN_SET_TITLE = "Image Generation and GANs";
    private static final String BUILT_IN_SET_KEY = "seed_image_generation_gans_v1";
    private static final List<SeedFlashcard> BUILT_IN_CARDS = List.of(
            new SeedFlashcard("Synthetic training dataset",
                    "A collection of artificially generated or modified examples used to train or supplement a model, often when real data is limited, sensitive, or costly to collect."),
            new SeedFlashcard("Computational efficiency",
                    "How effectively a model uses computing resources such as processing time, memory, and energy to train or generate images."),
            new SeedFlashcard("Style adherence",
                    "The degree to which generated images consistently follow a requested visual style, such as a medium, artist-inspired look, or set of design traits."),
            new SeedFlashcard("Biases",
                    "Systematic skews in training data or model behavior that can cause generated images to overrepresent, underrepresent, or stereotype people and subjects."),
            new SeedFlashcard("Activation function",
                    "A function applied to a neural network unit's weighted input that introduces nonlinearity, allowing the network to learn complex patterns."),
            new SeedFlashcard("Backpropagation",
                    "A training procedure that calculates how each model parameter contributed to an error and propagates gradients backward through the network using the chain rule."),
            new SeedFlashcard("Gradient descent",
                    "An optimization method that repeatedly adjusts model parameters in the direction that reduces the loss, using gradients of that loss."),
            new SeedFlashcard("Epoch",
                    "One complete pass through all examples in a training dataset."),
            new SeedFlashcard("Transparency",
                    "How clearly a model's training data, design, limitations, and generated-content practices are communicated and made understandable."),
            new SeedFlashcard("GAN (generative adversarial network)",
                    "A generative model made of two neural networks, a generator and a discriminator, trained in competition so the generator learns to create realistic samples."),
            new SeedFlashcard("Generator",
                    "The network in a GAN that transforms a noise vector or other input into a synthetic sample, such as an image."),
            new SeedFlashcard("Discriminator",
                    "The network in a GAN that evaluates samples and predicts whether they come from the training data or were produced by the generator."),
            new SeedFlashcard("Noise vector",
                    "A vector of randomly sampled numbers supplied to a generator; different vectors can produce different synthetic outputs."),
            new SeedFlashcard("Adversarial dynamic",
                    "The competitive training feedback between a GAN's generator and discriminator, where each network's improvement challenges the other."),
            new SeedFlashcard("Mode collapse",
                    "A GAN failure in which the generator produces only a narrow range of outputs and misses much of the variety present in the training data."),
            new SeedFlashcard("Hybrid model",
                    "A model that combines components or methods from different model families to use their complementary strengths."),
            new SeedFlashcard("VAE (variational autoencoder)",
                    "A generative model whose encoder maps input data to a probability distribution in a latent space and whose decoder reconstructs or generates data from samples in that space."),
            new SeedFlashcard("Latent space",
                    "A learned, usually lower-dimensional representation where points encode meaningful features of data; nearby points often correspond to similar outputs."),
            new SeedFlashcard("Flow-based model",
                    "A generative model that uses a sequence of invertible transformations to map a simple probability distribution to complex data, while allowing exact likelihood calculations.")
    );

    private record SeedFlashcard(String front, String back) {}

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
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS app_metadata (
                        key TEXT PRIMARY KEY,
                        value TEXT NOT NULL
                    )
                    """);
        }
        seedBuiltInStudySet();
    }

    private void seedBuiltInStudySet() throws SQLException {
        try (Connection connection = getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement check = connection.prepareStatement(
                        "SELECT 1 FROM app_metadata WHERE key = ?")) {
                    check.setString(1, BUILT_IN_SET_KEY);
                    try (ResultSet result = check.executeQuery()) {
                        if (result.next()) {
                            connection.commit();
                            return;
                        }
                    }
                }

                try (PreparedStatement insertSet = connection.prepareStatement(
                        "INSERT INTO study_sets(title, description) VALUES(?, ?)")) {
                    insertSet.setString(1, BUILT_IN_SET_TITLE);
                    insertSet.setString(2, "Key concepts in image generation, neural network training, GANs, and related generative models.");
                    insertSet.executeUpdate();
                }

                int setId;
                try (Statement statement = connection.createStatement();
                     ResultSet result = statement.executeQuery("SELECT last_insert_rowid()")) {
                    if (!result.next()) throw new SQLException("Could not read the built-in study set ID.");
                    setId = result.getInt(1);
                }

                try (PreparedStatement insertCard = connection.prepareStatement(
                        "INSERT INTO flashcards(set_id, front, back) VALUES(?, ?, ?)")) {
                    for (SeedFlashcard card : BUILT_IN_CARDS) {
                        insertCard.setInt(1, setId);
                        insertCard.setString(2, card.front());
                        insertCard.setString(3, card.back());
                        insertCard.addBatch();
                    }
                    insertCard.executeBatch();
                }

                try (PreparedStatement insertProgress = connection.prepareStatement(
                        "INSERT INTO study_progress(set_id, flashcards_known, flashcards_needs_review) VALUES(?, 0, ?)")) {
                    insertProgress.setInt(1, setId);
                    insertProgress.setInt(2, BUILT_IN_CARDS.size());
                    insertProgress.executeUpdate();
                }

                try (PreparedStatement markSeeded = connection.prepareStatement(
                        "INSERT INTO app_metadata(key, value) VALUES(?, ?)")) {
                    markSeeded.setString(1, BUILT_IN_SET_KEY);
                    markSeeded.setString(2, BUILT_IN_SET_TITLE);
                    markSeeded.executeUpdate();
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }
}
