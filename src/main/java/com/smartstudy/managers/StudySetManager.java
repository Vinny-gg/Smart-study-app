package com.smartstudy.managers;

import com.smartstudy.database.DatabaseManager;
import com.smartstudy.models.StudySet;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class StudySetManager {
    private final DatabaseManager database;

    public StudySetManager(DatabaseManager database) {
        this.database = database;
    }

    public List<StudySet> getAll() throws SQLException {
        List<StudySet> sets = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, title, description, created_at FROM study_sets ORDER BY title COLLATE NOCASE");
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                sets.add(readSet(results));
            }
        }
        return sets;
    }

    public Optional<StudySet> getById(int id) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, title, description, created_at FROM study_sets WHERE id = ?")) {
            statement.setInt(1, id);
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? Optional.of(readSet(results)) : Optional.empty();
            }
        }
    }

    public int create(String title, String description) throws SQLException {
        String cleanTitle = requireText(title, "Study set name");
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO study_sets(title, description) VALUES(?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, cleanTitle);
            statement.setString(2, description == null ? "" : description.trim());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The study set was saved, but its ID could not be read.");
                }
                int id = keys.getInt(1);
                try (PreparedStatement progress = connection.prepareStatement(
                        "INSERT INTO study_progress(set_id) VALUES(?)")) {
                    progress.setInt(1, id);
                    progress.executeUpdate();
                }
                return id;
            }
        }
    }

    public void update(int id, String title, String description) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE study_sets SET title = ?, description = ? WHERE id = ?")) {
            statement.setString(1, requireText(title, "Study set name"));
            statement.setString(2, description == null ? "" : description.trim());
            statement.setInt(3, id);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("The study set no longer exists.");
            }
        }
    }

    public void delete(int id) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM study_sets WHERE id = ?")) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("The study set no longer exists.");
            }
        }
    }

    private static StudySet readSet(ResultSet result) throws SQLException {
        return new StudySet(result.getInt("id"), result.getString("title"), result.getString("description"),
                LocalDateTime.parse(result.getString("created_at").replace(' ', 'T')));
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " cannot be empty.");
        }
        return value.trim();
    }
}
