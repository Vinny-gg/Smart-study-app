package com.smartstudy.controllers;

import com.smartstudy.database.DatabaseManager;
import com.smartstudy.managers.FlashcardManager;
import com.smartstudy.managers.ProgressManager;
import com.smartstudy.managers.QuizManager;
import com.smartstudy.managers.StudySetManager;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

public class MainController extends BorderPane {
    private final StudySetManager studySets;
    private final FlashcardManager flashcards;
    private final QuizManager quizzes;
    private final ProgressManager progress;
    private final StudySetController studySetController;
    private final FlashcardController flashcardController;
    private final QuizController quizController;
    private final ProgressController progressController;
    private final Label pageTitle = new Label("Your study dashboard");

    public MainController(DatabaseManager database) {
        studySets = new StudySetManager(database);
        flashcards = new FlashcardManager(database);
        quizzes = new QuizManager(database, flashcards);
        progress = new ProgressManager(database);
        studySetController = new StudySetController(studySets, flashcards, this::openFlashcards,
                this::startQuiz, this::refreshDashboard);
        flashcardController = new FlashcardController(flashcards);
        quizController = new QuizController(quizzes);
        progressController = new ProgressController(progress);

        getStyleClass().add("app-root");
        ThemeManager.apply(this);
        setTop(createHeader());
        showDashboard();
    }

    private HBox createHeader() {
        Label brand = new Label("✦  SMART STUDY");
        brand.getStyleClass().add("brand");
        Button dashboard = navButton("Dashboard", this::showDashboard);
        Button stats = navButton("Progress", this::showProgress);
        Button themeToggle = new Button();
        themeToggle.getStyleClass().add("theme-toggle");
        themeToggle.setOnAction(event -> {
            ThemeManager.toggle();
            ThemeManager.apply(this);
            updateThemeButton(themeToggle);
        });
        updateThemeButton(themeToggle);
        HBox navigation = new HBox(8, dashboard, stats, themeToggle);
        HBox header = new HBox(22, brand, navigation);
        header.setPadding(new Insets(20, 34, 20, 34));
        header.getStyleClass().add("top-bar");
        HBox.setHgrow(navigation, Priority.ALWAYS);
        return header;
    }

    private void updateThemeButton(Button button) {
        button.setText(ThemeManager.isDarkMode() ? "☀ Light mode" : "☾ Dark mode");
        button.setAccessibleText(ThemeManager.isDarkMode() ? "Switch to light mode" : "Switch to dark mode");
    }

    private Button navButton(String text, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add("nav-button");
        button.setOnAction(event -> action.run());
        return button;
    }

    private void showDashboard() {
        pageTitle.setText("Your study dashboard");
        try {
            setCenter(studySetController.createDashboard());
        } catch (Exception exception) {
            showError(exception);
        }
    }

    private void refreshDashboard() {
        showDashboard();
    }

    private void openFlashcards(int setId) {
        try {
            setCenter(flashcardController.createView(setId, studySets.getById(setId).orElseThrow().title(),
                    this::showDashboard));
        } catch (Exception exception) {
            showError(exception);
        }
    }

    private void startQuiz(int setId) {
        try {
            var set = studySets.getById(setId).orElseThrow();
            setCenter(quizController.createView(setId, set.title(), this::showDashboard));
        } catch (Exception exception) {
            showError(exception);
        }
    }

    private void showProgress() {
        try {
            setCenter(progressController.createView(this::showDashboard));
        } catch (Exception exception) {
            showError(exception);
        }
    }

    private void showError(Exception exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        ThemeManager.styleDialog(alert);
        alert.setTitle("Smart Study");
        alert.setHeaderText("Something went wrong");
        alert.setContentText(exception.getMessage() == null ? "Please try again." : exception.getMessage());
        alert.showAndWait();
    }
}
