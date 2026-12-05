package com.smartstudy.managers;

import com.smartstudy.database.DatabaseManager;
import com.smartstudy.models.QuizAttempt;
import com.smartstudy.models.StudySet;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProgressManager {
    private final DatabaseManager database;

    public ProgressManager(DatabaseManager database) {
        this.database = database;
    }

    public List<SetProgress> getAllProgress() throws SQLException {
        List<SetProgress> progress = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT s.id, s.title, p.flashcards_known, p.flashcards_needs_review, p.last_studied_at,
                            (SELECT COUNT(*) FROM quiz_attempts q WHERE q.set_id = s.id) AS quiz_count,
                            (SELECT AVG(percentage) FROM quiz_attempts q WHERE q.set_id = s.id) AS average_score
                     FROM study_sets s
                     LEFT JOIN study_progress p ON p.set_id = s.id
                     ORDER BY s.title COLLATE NOCASE
                     """);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                String lastStudied = results.getString("last_studied_at");
                progress.add(new SetProgress(results.getInt("id"), results.getString("title"),
                        results.getInt("flashcards_known"), results.getInt("flashcards_needs_review"),
                        results.getInt("quiz_count"), results.getDouble("average_score"),
                        lastStudied == null ? null : LocalDateTime.parse(lastStudied.replace(' ', 'T'))));
            }
        }
        return progress;
    }

    public List<QuizAttempt> getAttempts(int setId) throws SQLException {
        List<QuizAttempt> attempts = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, set_id, score, total_questions, percentage, completed_at
                     FROM quiz_attempts WHERE set_id = ? ORDER BY completed_at DESC, id DESC
                     """)) {
            statement.setInt(1, setId);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    attempts.add(new QuizAttempt(results.getInt("id"), results.getInt("set_id"),
                            results.getInt("score"), results.getInt("total_questions"),
                            results.getDouble("percentage"),
                            LocalDateTime.parse(results.getString("completed_at").replace(' ', 'T'))));
                }
            }
        }
        return attempts;
    }

    public record SetProgress(int setId, String title, int knownCards, int cardsToReview,
                              int quizCount, double averageScore, LocalDateTime lastStudiedAt) {
    }
}
