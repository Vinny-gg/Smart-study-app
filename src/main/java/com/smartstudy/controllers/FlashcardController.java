package com.smartstudy.controllers;

import com.smartstudy.managers.FlashcardManager;
import com.smartstudy.models.Flashcard;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FlashcardController {
    private final FlashcardManager manager;

    public FlashcardController(FlashcardManager manager) {
        this.manager = manager;
    }

    public Node createView(int setId, String setTitle, Runnable back) throws Exception {
        List<Flashcard> cards = new ArrayList<>(manager.getForSet(setId));
        BorderPane page = new BorderPane();
        page.setPadding(new Insets(34, 42, 42, 42));
        VBox heading = new VBox(8, StudySetController.title(setTitle + " · Flashcards"),
                StudySetController.muted("Reveal each answer, then mark how well you know it."));
        HBox top = new HBox(heading);
        Button backButton = new Button("← Dashboard");
        backButton.getStyleClass().add("text-button");
        backButton.setOnAction(event -> back.run());
        BorderPane header = new BorderPane();
        header.setLeft(backButton);
        header.setCenter(heading);
        BorderPane.setAlignment(heading, Pos.CENTER);
        header.setPadding(new Insets(0, 0, 22, 0));
        page.setTop(header);
        if (cards.isEmpty()) {
            VBox empty = new VBox(12, StudySetController.title("No flashcards yet"),
                    StudySetController.muted("Add your first question and answer to begin."));
            empty.setAlignment(Pos.CENTER);
            Button add = new Button("+ Add flashcard");
            add.getStyleClass().add("primary-button");
            add.setOnAction(event -> showCardDialog(setId, null, back));
            empty.getChildren().add(add);
            page.setCenter(empty);
            return page;
        }
        VBox content = new VBox(17);
        content.setAlignment(Pos.CENTER);
        HBox toolbar = new HBox(9);
        toolbar.setAlignment(Pos.CENTER);
        final int[] index = {0};
        final boolean[] revealed = {false};
        Button add = new Button("+ Add card");
        add.getStyleClass().add("secondary-button");
        add.setOnAction(event -> showCardDialog(setId, null, back));
        Button edit = new Button("Edit current");
        edit.getStyleClass().add("secondary-button");
        edit.setOnAction(event -> showCardDialog(setId, cards.get(index[0]), back));
        Button delete = new Button("Delete current");
        delete.getStyleClass().add("review-button");
        delete.setOnAction(event -> deleteCard(cards.get(index[0]), back));
        Button shuffle = new Button("⇄ Shuffle");
        shuffle.getStyleClass().add("secondary-button");
        Label counter = new Label();
        counter.getStyleClass().add("muted");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        toolbar.getChildren().addAll(counter, spacer, shuffle, edit, delete, add);

        StackPane cardSurface = new StackPane();
        cardSurface.setMinHeight(290);
        cardSurface.setMaxWidth(700);
        cardSurface.getStyleClass().add("flashcard-surface");
        Label front = new Label();
        front.setWrapText(true);
        front.setAlignment(Pos.CENTER);
        front.getStyleClass().add("flashcard-text");
        Label backText = new Label();
        backText.setWrapText(true);
        backText.setAlignment(Pos.CENTER);
        backText.getStyleClass().addAll("flashcard-text", "answer-text");
        VBox textHolder = new VBox(16, new Label("QUESTION"), front, backText);
        textHolder.setAlignment(Pos.CENTER);
        textHolder.setPadding(new Insets(40));
        cardSurface.getChildren().add(textHolder);
        Button reveal = new Button("Reveal answer");
        reveal.getStyleClass().add("secondary-button");
        Button previous = new Button("← Previous");
        previous.getStyleClass().add("secondary-button");
        Button next = new Button("Next →");
        next.getStyleClass().add("secondary-button");
        Button known = new Button("✓  Known");
        known.getStyleClass().add("success-button");
        Button needsReview = new Button("↻  Needs review");
        needsReview.getStyleClass().add("review-button");
        HBox navigation = new HBox(10, previous, reveal, next);
        navigation.setAlignment(Pos.CENTER);
        HBox statusActions = new HBox(10, needsReview, known);
        statusActions.setAlignment(Pos.CENTER);
        content.getChildren().addAll(toolbar, cardSurface, navigation, statusActions);
        page.setCenter(content);

        Runnable render = () -> {
            Flashcard current = cards.get(index[0]);
            counter.setText((index[0] + 1) + " / " + cards.size());
            front.setText(current.front());
            backText.setText(revealed[0] ? current.back() : "");
            backText.setVisible(revealed[0]);
            backText.setManaged(revealed[0]);
            reveal.setText(revealed[0] ? "Hide answer" : "Reveal answer");
            previous.setDisable(index[0] == 0);
            next.setDisable(index[0] == cards.size() - 1);
        };
        render.run();
        reveal.setOnAction(event -> { revealed[0] = !revealed[0]; render.run(); });
        previous.setOnAction(event -> { if (index[0] > 0) index[0]--; revealed[0] = false; render.run(); });
        next.setOnAction(event -> { if (index[0] < cards.size() - 1) index[0]++; revealed[0] = false; render.run(); });
        shuffle.setOnAction(event -> { Collections.shuffle(cards); index[0] = 0; revealed[0] = false; render.run(); });
        known.setOnAction(event -> updateStatus(cards.get(index[0]), Flashcard.Status.KNOWN, render));
        needsReview.setOnAction(event -> updateStatus(cards.get(index[0]), Flashcard.Status.NEEDS_REVIEW, render));
        return page;
    }

    private void updateStatus(Flashcard card, Flashcard.Status status, Runnable refresh) {
        try {
            manager.updateStatus(card.id(), status);
            refresh.run();
        } catch (Exception exception) {
            StudySetController.showError(exception);
        }
    }

    private void showCardDialog(int setId, Flashcard existing, Runnable back) {
        Dialog<ButtonType> dialog = new Dialog<>();
        ThemeManager.styleDialog(dialog);
        dialog.setTitle(existing == null ? "Add flashcard" : "Edit flashcard");
        dialog.setHeaderText(existing == null ? "Create a flashcard" : "Edit this flashcard");
        ButtonType save = new ButtonType("Save card", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        TextArea front = new TextArea(existing == null ? "" : existing.front());
        front.setPromptText("Question or term");
        front.setPrefRowCount(3);
        TextArea answer = new TextArea(existing == null ? "" : existing.back());
        answer.setPromptText("Answer or definition");
        answer.setPrefRowCount(3);
        VBox form = new VBox(8, new Label("Front"), front, new Label("Back"), answer);
        form.setPadding(new Insets(10));
        dialog.getDialogPane().setContent(form);
        dialog.setResultConverter(button -> button == save ? save : null);
        dialog.showAndWait().filter(button -> button == save).ifPresent(button -> {
            try {
                if (existing == null) manager.create(setId, front.getText(), answer.getText());
                else manager.update(existing.id(), front.getText(), answer.getText());
                back.run();
            } catch (Exception exception) {
                StudySetController.showError(exception);
            }
        });
    }

    private void deleteCard(Flashcard card, Runnable back) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete this flashcard? This cannot be undone.", ButtonType.CANCEL, ButtonType.OK);
        ThemeManager.styleDialog(confirm);
        confirm.setHeaderText("Delete flashcard?");
        confirm.showAndWait().filter(button -> button == ButtonType.OK).ifPresent(button -> {
            try {
                manager.delete(card.id());
                back.run();
            } catch (Exception exception) {
                StudySetController.showError(exception);
            }
        });
    }
}
