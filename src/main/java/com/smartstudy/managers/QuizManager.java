package com.smartstudy.managers;

import com.smartstudy.database.DatabaseManager;
import com.smartstudy.models.Flashcard;
import com.smartstudy.models.Quiz;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class QuizManager {
    private final DatabaseManager database;
    private final FlashcardManager flashcards;

    public QuizManager(DatabaseManager database, FlashcardManager flashcards) {
        this.database = database;
        this.flashcards = flashcards;
    }

    public Quiz generate(int setId, String setTitle) throws SQLException {
        List<Flashcard> cards = flashcards.getForSet(setId);
        if (cards.size() < 2) {
            throw new IllegalArgumentException("Add at least two flashcards to this set to create a quiz.");
        }
        if (cards.stream().map(Flashcard::back).distinct().count() < 2) {
            throw new IllegalArgumentException("Add cards with at least two different answers to create a quiz.");
        }
        List<Flashcard> prompts = new ArrayList<>(cards);
        Collections.shuffle(prompts);
        List<Quiz.Question> questions = new ArrayList<>();
        for (Flashcard prompt : prompts) {
            List<String> distractors = cards.stream()
                    .filter(card -> card.id() != prompt.id())
                    .map(Flashcard::back)
                    .distinct()
                    .toList();
            Collections.shuffle(distractors);
            List<String> options = new ArrayList<>();
            options.add(prompt.back());
            distractors.stream().limit(3).forEach(options::add);
            Collections.shuffle(options);
            questions.add(new Quiz.Question(prompt.front(), options, prompt.back()));
        }
        return new Quiz(setId, setTitle, questions);
    }

    public void saveAttempt(int setId, int score, int totalQuestions) throws SQLException {
        if (totalQuestions <= 0 || score < 0 || score > totalQuestions) {
            throw new IllegalArgumentException("Quiz score is invalid.");
        }
        double percentage = score * 100.0 / totalQuestions;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO quiz_attempts(set_id, score, total_questions, percentage) VALUES(?, ?, ?, ?)
                     """)) {
            statement.setInt(1, setId);
            statement.setInt(2, score);
            statement.setInt(3, totalQuestions);
            statement.setDouble(4, percentage);
            statement.executeUpdate();
        }
    }
}
