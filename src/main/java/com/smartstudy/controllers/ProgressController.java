package com.smartstudy.controllers;

import com.smartstudy.managers.ProgressManager;
import com.smartstudy.models.QuizAttempt;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.format.DateTimeFormatter;

public class ProgressController {
    private final ProgressManager manager;

    public ProgressController(ProgressManager manager) {
        this.manager = manager;
    }

    public Node createView(Runnable back) throws Exception {
        VBox page = new VBox(20);
        page.setPadding(new Insets(34, 42, 42, 42));
        Button backButton = new Button("← Dashboard");
        backButton.getStyleClass().add("text-button");
        backButton.setOnAction(event -> back.run());
        page.getChildren().addAll(backButton, StudySetController.title("Learning progress"),
                StudySetController.muted("A clear view of your practice across every study set."));
        var progress = manager.getAllProgress();
        if (progress.isEmpty()) {
            VBox empty = new VBox(10, StudySetController.title("Your progress starts here"),
                    StudySetController.muted("Create a study set and start reviewing cards or taking quizzes."));
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(55));
            empty.getStyleClass().add("empty-card");
            page.getChildren().add(empty);
        }
        for (var item : progress) {
            VBox panel = new VBox(13);
            panel.getStyleClass().add("study-card");
            panel.setPadding(new Insets(20));
            Label heading = StudySetController.title(item.title());
            Label details = new Label(item.knownCards() + " known  ·  " + item.cardsToReview()
                    + " to review  ·  " + item.quizCount() + " quizzes  ·  "
                    + (item.quizCount() == 0 ? "—" : Math.round(item.averageScore()) + "% avg score"));
            details.getStyleClass().add("muted");
            Label lastStudied = new Label(item.lastStudiedAt() == null ? "Not reviewed yet"
                    : "Last flashcard review: " + item.lastStudiedAt().format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a")));
            lastStudied.getStyleClass().add("muted");
            panel.getChildren().addAll(heading, details, lastStudied);
            var attempts = manager.getAttempts(item.setId());
            if (!attempts.isEmpty()) {
                Label historyTitle = new Label("QUIZ HISTORY");
                historyTitle.getStyleClass().add("stat-caption");
                VBox history = new VBox(6);
                for (QuizAttempt attempt : attempts) {
                    Label row = new Label(attempt.completedAt().format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a"))
                            + "    " + attempt.score() + "/" + attempt.totalQuestions()
                            + "    " + Math.round(attempt.percentage()) + "%");
                    row.getStyleClass().add("history-row");
                    history.getChildren().add(row);
                }
                panel.getChildren().addAll(historyTitle, history);
            }
            page.getChildren().add(panel);
        }
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("transparent-scroll");
        return scroll;
    }
}
