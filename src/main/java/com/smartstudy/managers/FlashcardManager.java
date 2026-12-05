package com.smartstudy.managers;

import com.smartstudy.database.DatabaseManager;
import com.smartstudy.models.Flashcard;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FlashcardManager {
    private final DatabaseManager database;

    public FlashcardManager(DatabaseManager database) {
        this.database = database;
    }

    public List<Flashcard> getForSet(int setId) throws SQLException {
        List<Flashcard> cards = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, set_id, front, back, status, created_at
                     FROM flashcards WHERE set_id = ? ORDER BY id
                     """)) {
            statement.setInt(1, setId);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    cards.add(readCard(results));
                }
            }
        }
        return cards;
    }

    public int create(int setId, String front, String back) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO flashcards(set_id, front, back) VALUES(?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, setId);
            statement.setString(2, requireText(front, "Front"));
            statement.setString(3, requireText(back, "Back"));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The flashcard was saved, but its ID could not be read.");
                }
                int id = keys.getInt(1);
                refreshProgress(connection, setId, true);
                return id;
            }
        }
    }

    public void update(int id, String front, String back) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE flashcards SET front = ?, back = ? WHERE id = ?")) {
            statement.setString(1, requireText(front, "Front"));
            statement.setString(2, requireText(back, "Back"));
            statement.setInt(3, id);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("The flashcard no longer exists.");
            }
        }
    }

    public void updateStatus(int id, Flashcard.Status status) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE flashcards SET status = ? WHERE id = ?")) {
            statement.setString(1, status.name());
            statement.setInt(2, id);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("The flashcard no longer exists.");
            }
            try (PreparedStatement setLookup = connection.prepareStatement(
                    "SELECT set_id FROM flashcards WHERE id = ?")) {
                setLookup.setInt(1, id);
                try (ResultSet result = setLookup.executeQuery()) {
                    if (result.next()) refreshProgress(connection, result.getInt(1), true);
                }
            }
        }
    }

    public void delete(int id) throws SQLException {
        try (Connection connection = database.getConnection()) {
            int setId;
            try (PreparedStatement lookup = connection.prepareStatement("SELECT set_id FROM flashcards WHERE id = ?")) {
                lookup.setInt(1, id);
                try (ResultSet result = lookup.executeQuery()) {
                    if (!result.next()) throw new SQLException("The flashcard no longer exists.");
                    setId = result.getInt(1);
                }
            }
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM flashcards WHERE id = ?")) {
                delete.setInt(1, id);
                delete.executeUpdate();
            }
            refreshProgress(connection, setId, true);
        }
    }

    private static void refreshProgress(Connection connection, int setId, boolean studied) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement("""
                INSERT INTO study_progress(set_id, flashcards_known, flashcards_needs_review, last_studied_at)
                SELECT ?, SUM(CASE WHEN status = 'KNOWN' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN status = 'NEEDS_REVIEW' THEN 1 ELSE 0 END),
                       CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END
                FROM flashcards WHERE set_id = ?
                ON CONFLICT(set_id) DO UPDATE SET
                    flashcards_known = excluded.flashcards_known,
                    flashcards_needs_review = excluded.flashcards_needs_review,
                    last_studied_at = CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE study_progress.last_studied_at END
                """)) {
            update.setInt(1, setId);
            update.setBoolean(2, studied);
            update.setInt(3, setId);
            update.setBoolean(4, studied);
            update.executeUpdate();
        }
    }

    private static Flashcard readCard(ResultSet result) throws SQLException {
        return new Flashcard(result.getInt("id"), result.getInt("set_id"), result.getString("front"),
                result.getString("back"), Flashcard.Status.valueOf(result.getString("status")),
                LocalDateTime.parse(result.getString("created_at").replace(' ', 'T')));
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " cannot be empty.");
        return value.trim();
    }
}
