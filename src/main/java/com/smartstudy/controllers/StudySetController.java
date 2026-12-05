package com.smartstudy.controllers;

import com.smartstudy.managers.FlashcardManager;
import com.smartstudy.managers.StudySetManager;
import com.smartstudy.models.StudySet;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.SQLException;
import java.util.function.IntConsumer;

public class StudySetController {
    private final StudySetManager studySets;
    private final FlashcardManager flashcards;
    private final IntConsumer openCards;
    private final IntConsumer startQuiz;
    private final Runnable refresh;

    public StudySetController(StudySetManager studySets, FlashcardManager flashcards,
                              IntConsumer openCards, IntConsumer startQuiz, Runnable refresh) {
        this.studySets = studySets;
        this.flashcards = flashcards;
        this.openCards = openCards;
        this.startQuiz = startQuiz;
        this.refresh = refresh;
    }

    public Node createDashboard() throws SQLException {
        VBox page = new VBox(22);
        page.setPadding(new Insets(34, 42, 42, 42));
        HBox intro = new HBox(15);
        intro.setAlignment(Pos.CENTER_LEFT);
        VBox heading = new VBox(6, title("Your study dashboard"), muted("Build a routine, one small session at a time."));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button create = new Button("+  New study set");
        create.getStyleClass().add("primary-button");
        create.setOnAction(event -> showSetDialog(null));
        intro.getChildren().addAll(heading, spacer, create);

        var sets = studySets.getAll();
        int cardsCount = 0;
        for (StudySet set : sets) cardsCount += flashcards.getForSet(set.id()).size();
        HBox summary = new HBox(14, statCard("STUDY SETS", String.valueOf(sets.size())),
                statCard("FLASHCARDS", String.valueOf(cardsCount)));
        summary.getStyleClass().add("stats-row");
        page.getChildren().addAll(intro, summary);

        Label section = title("Your study sets");
        page.getChildren().add(section);
        if (sets.isEmpty()) {
            VBox empty = new VBox(10, title("A fresh start"),
                    muted("Create your first study set, then add cards to start learning."));
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(55));
            empty.getStyleClass().add("empty-card");
            page.getChildren().add(empty);
        } else {
            TilePane grid = new TilePane();
            grid.setHgap(16);
            grid.setVgap(16);
            grid.setPrefColumns(2);
            grid.setTileAlignment(Pos.TOP_LEFT);
            for (StudySet set : sets) grid.getChildren().add(createSetCard(set));
            page.getChildren().add(grid);
        }
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("transparent-scroll");
        return scroll;
    }

    private Node createSetCard(StudySet set) throws SQLException {
        int cardCount = flashcards.getForSet(set.id()).size();
        VBox card = new VBox(12);
        card.setPadding(new Insets(22));
        card.setPrefWidth(390);
        card.getStyleClass().add("study-card");
        HBox top = new HBox(10);
        VBox name = new VBox(5, title(set.title()), muted(cardCount + (cardCount == 1 ? " flashcard" : " flashcards")));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button edit = new Button("Edit");
        edit.getStyleClass().add("compact-button");
        edit.setOnAction(event -> showSetDialog(set));
        Button delete = new Button("Delete");
        delete.getStyleClass().addAll("compact-button", "danger-button");
        delete.setOnAction(event -> deleteSet(set));
        HBox setActions = new HBox(5, edit, delete);
        top.getChildren().addAll(name, spacer, setActions);
        Label description = muted(set.description().isBlank() ? "No description yet." : set.description());
        description.setWrapText(true);
        HBox actions = new HBox(9);
        Button cards = new Button("Flashcards");
        cards.getStyleClass().add("secondary-button");
        cards.setOnAction(event -> openCards.accept(set.id()));
        Button quiz = new Button("Take quiz");
        quiz.getStyleClass().add("primary-button");
        quiz.setDisable(cardCount < 2);
        quiz.setTooltip(new Tooltip(cardCount < 2 ? "Add at least two flashcards to start a quiz." : ""));
        quiz.setOnAction(event -> startQuiz.accept(set.id()));
        actions.getChildren().addAll(cards, quiz);
        card.getChildren().addAll(top, description, actions);
        return card;
    }

    private void showSetDialog(StudySet existing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        ThemeManager.styleDialog(dialog);
        dialog.setTitle(existing == null ? "Create study set" : "Edit study set");
        dialog.setHeaderText(existing == null ? "Create a new study set" : "Update your study set");
        ButtonType save = new ButtonType(existing == null ? "Create set" : "Save changes", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        TextField name = new TextField(existing == null ? "" : existing.title());
        name.setPromptText("e.g. Biology midterm");
        TextArea description = new TextArea(existing == null ? "" : existing.description());
        description.setPromptText("What are you studying?");
        description.setPrefRowCount(3);
        VBox form = new VBox(10, new Label("Name"), name, new Label("Description"), description);
        form.setPadding(new Insets(10));
        dialog.getDialogPane().setContent(form);
        dialog.setResultConverter(button -> button == save ? save : null);
        dialog.showAndWait().filter(button -> button == save).ifPresent(button -> {
            try {
                if (existing == null) studySets.create(name.getText(), description.getText());
                else studySets.update(existing.id(), name.getText(), description.getText());
                refresh.run();
            } catch (Exception exception) {
                showError(exception);
            }
        });
    }

    private void deleteSet(StudySet set) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Delete “" + set.title()
                + "” and all its flashcards and quiz history?", ButtonType.CANCEL, ButtonType.OK);
        ThemeManager.styleDialog(confirm);
        confirm.setHeaderText("Delete study set?");
        confirm.showAndWait().filter(button -> button == ButtonType.OK).ifPresent(button -> {
            try {
                studySets.delete(set.id());
                refresh.run();
            } catch (Exception exception) {
                showError(exception);
            }
        });
    }

    static Label title(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    static Label muted(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted");
        return label;
    }

    static VBox statCard(String label, String value) {
        Label caption = new Label(label);
        caption.getStyleClass().add("stat-caption");
        Label number = new Label(value);
        number.getStyleClass().add("stat-number");
        VBox box = new VBox(7, caption, number);
        box.getStyleClass().add("stat-card");
        box.setPadding(new Insets(18, 22, 18, 22));
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    static void showError(Exception exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        ThemeManager.styleDialog(alert);
        alert.setTitle("Smart Study");
        alert.setHeaderText("Could not save your changes");
        alert.setContentText(exception.getMessage() == null ? "Please try again." : exception.getMessage());
        alert.showAndWait();
    }
}
