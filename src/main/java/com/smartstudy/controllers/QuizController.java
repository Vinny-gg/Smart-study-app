package com.smartstudy.controllers;

import com.smartstudy.managers.QuizManager;
import com.smartstudy.models.Quiz;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public class QuizController {
    private final QuizManager manager;

    public QuizController(QuizManager manager) {
        this.manager = manager;
    }

    public Node createView(int setId, String setTitle, Runnable back) throws Exception {
        Quiz quiz = manager.generate(setId, setTitle);
        BorderPane page = new BorderPane();
        page.setPadding(new Insets(34, 42, 42, 42));
        Button backButton = new Button("← Dashboard");
        backButton.getStyleClass().add("text-button");
        backButton.setOnAction(event -> back.run());
        VBox heading = new VBox(8, StudySetController.title(setTitle + " · Quiz"),
                StudySetController.muted("Choose the best answer. You will get feedback right away."));
        BorderPane header = new BorderPane();
        header.setLeft(backButton);
        header.setCenter(heading);
        BorderPane.setAlignment(heading, Pos.CENTER);
        page.setTop(header);
        VBox content = new VBox(18);
        content.setAlignment(Pos.CENTER);
        content.setMaxWidth(700);
        Label progress = new Label();
        progress.getStyleClass().add("muted");
        Label prompt = new Label();
        prompt.setWrapText(true);
        prompt.getStyleClass().add("quiz-prompt");
        VBox options = new VBox(10);
        Label feedback = new Label();
        feedback.setWrapText(true);
        Button next = new Button("Next question →");
        next.getStyleClass().add("primary-button");
        next.setDisable(true);
        content.getChildren().addAll(progress, prompt, options, feedback, next);
        page.setCenter(content);
        final int[] index = {0};
        final int[] score = {0};
        final boolean[] answered = {false};
        Runnable render = () -> {
            Quiz.Question question = quiz.questions().get(index[0]);
            progress.setText("QUESTION " + (index[0] + 1) + " OF " + quiz.questions().size());
            prompt.setText(question.prompt());
            feedback.setText("");
            options.getChildren().clear();
            next.setDisable(true);
            next.setText(index[0] == quiz.questions().size() - 1 ? "Finish quiz" : "Next question →");
            answered[0] = false;
            for (String option : question.options()) {
                Button choice = new Button(option);
                choice.setMaxWidth(Double.MAX_VALUE);
                choice.setWrapText(true);
                choice.getStyleClass().add("option-button");
                choice.setOnAction(event -> {
                    if (answered[0]) return;
                    answered[0] = true;
                    boolean correct = option.equals(question.correctAnswer());
                    if (correct) {
                        score[0]++;
                        feedback.setText("Correct — nice work!");
                        feedback.getStyleClass().setAll("feedback", "feedback-correct");
                        choice.getStyleClass().add("option-correct");
                    } else {
                        feedback.setText("Not quite. The correct answer is: " + question.correctAnswer());
                        feedback.getStyleClass().setAll("feedback", "feedback-incorrect");
                        choice.getStyleClass().add("option-incorrect");
                        options.getChildren().stream().filter(node -> node instanceof Button)
                                .map(node -> (Button) node)
                                .filter(button -> button.getText().equals(question.correctAnswer()))
                                .forEach(button -> button.getStyleClass().add("option-correct"));
                    }
                    next.setDisable(false);
                });
                options.getChildren().add(choice);
            }
        };
        render.run();
        next.setOnAction(event -> {
            if (index[0] < quiz.questions().size() - 1) {
                index[0]++;
                render.run();
            } else {
                finish(page, setId, score[0], quiz.questions().size(), back);
            }
        });
        return page;
    }

    private void finish(BorderPane page, int setId, int score, int total, Runnable back) {
        try {
            manager.saveAttempt(setId, score, total);
            Label result = new Label(score + " / " + total);
            result.getStyleClass().add("result-score");
            Label percentage = new Label(Math.round(score * 100.0 / total) + "% correct");
            percentage.getStyleClass().add("section-title");
            Label message = new Label(score == total ? "Perfect score! Keep it up."
                    : "Every attempt helps strengthen what you know.");
            message.getStyleClass().add("muted");
            Button dashboard = new Button("Back to dashboard");
            dashboard.getStyleClass().add("primary-button");
            dashboard.setOnAction(event -> back.run());
            VBox resultView = new VBox(13, new Label("QUIZ COMPLETE"), result, percentage, message, dashboard);
            resultView.setAlignment(Pos.CENTER);
            resultView.getStyleClass().add("result-card");
            resultView.setPadding(new Insets(48));
            page.setCenter(resultView);
        } catch (Exception exception) {
            StudySetController.showError(exception);
        }
    }
}
