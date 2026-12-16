package com.smartstudy.managers;

import com.smartstudy.database.DatabaseManager;
import com.smartstudy.models.Flashcard;
import com.smartstudy.models.Quiz;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudyFlowTest {
    @TempDir
    Path temporaryDirectory;

    private DatabaseManager database;
    private StudySetManager sets;
    private FlashcardManager cards;
    private QuizManager quizzes;
    private ProgressManager progress;

    @BeforeEach
    void setUp() throws SQLException {
        database = new DatabaseManager(temporaryDirectory.resolve("study.db"));
        database.initialize();
        sets = new StudySetManager(database);
        cards = new FlashcardManager(database);
        quizzes = new QuizManager(database, cards);
        progress = new ProgressManager(database);
    }

    @Test
    void persistsStudyContentProgressAndQuizHistory() throws Exception {
        int setId = sets.create("Biology", "Cell basics");
        int first = cards.create(setId, "Mitochondria", "Energy production");
        cards.create(setId, "Nucleus", "Contains DNA");
        cards.updateStatus(first, Flashcard.Status.KNOWN);

        Quiz quiz = quizzes.generate(setId, "Biology");
        assertEquals(2, quiz.questions().size());
        for (Quiz.Question question : quiz.questions()) {
            assertTrue(question.options().contains(question.correctAnswer()));
            assertEquals(1, question.options().stream().filter(question.correctAnswer()::equals).count());
            assertTrue(question.options().size() >= 2);
        }
        quizzes.saveAttempt(setId, 1, 2);

        var setProgress = progress.getAllProgress().get(0);
        assertEquals(1, setProgress.knownCards());
        assertEquals(1, setProgress.cardsToReview());
        assertEquals(1, setProgress.quizCount());
        assertEquals(50.0, setProgress.averageScore(), 0.01);
        assertEquals(1, progress.getAttempts(setId).get(0).score());
    }

    @Test
    void deletingStudySetCascadesToCardsAndProgress() throws Exception {
        int setId = sets.create("History", "");
        cards.create(setId, "Question", "Answer");
        sets.delete(setId);
        assertTrue(sets.getById(setId).isEmpty());
        assertTrue(progress.getAllProgress().stream().noneMatch(item -> item.setId() == setId));
    }

    @Test
    void initializesBuiltInImageGenerationSetOnce() throws Exception {
        var builtInSet = sets.getAll().stream()
                .filter(set -> set.title().equals("Image Generation and GANs"))
                .findFirst()
                .orElseThrow();
        var builtInCards = cards.getForSet(builtInSet.id());

        assertEquals(19, builtInCards.size());
        assertEquals(List.of(
                "Synthetic training dataset", "Computational efficiency", "Style adherence", "Biases",
                "Activation function", "Backpropagation", "Gradient descent", "Epoch", "Transparency",
                "GAN (generative adversarial network)", "Generator", "Discriminator", "Noise vector",
                "Adversarial dynamic", "Mode collapse", "Hybrid model", "VAE (variational autoencoder)",
                "Latent space", "Flow-based model"
        ), builtInCards.stream().map(Flashcard::front).toList());
        assertTrue(builtInCards.stream().allMatch(card -> !card.front().isBlank() && !card.back().isBlank()));

        database.initialize();

        assertEquals(1, sets.getAll().stream()
                .filter(set -> set.title().equals("Image Generation and GANs"))
                .count());
        assertEquals(19, cards.getForSet(builtInSet.id()).size());
    }

    @Test
    void validatesRequiredStudyContentAndQuizSize() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> sets.create("  ", ""));
        int setId = sets.create("Languages", "");
        assertThrows(IllegalArgumentException.class, () -> cards.create(setId, "Hello", " "));
        cards.create(setId, "Hello", "Hola");
        assertThrows(IllegalArgumentException.class, () -> quizzes.generate(setId, "Languages"));
    }

    @Test
    void quizRequiresDistinctAnswersForMeaningfulDistractors() throws Exception {
        int setId = sets.create("Vocabulary", "");
        cards.create(setId, "Hi", "Hello");
        cards.create(setId, "Hey", "Hello");
        assertThrows(IllegalArgumentException.class, () -> quizzes.generate(setId, "Vocabulary"));
    }
}
