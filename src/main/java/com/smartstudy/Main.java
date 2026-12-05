package com.smartstudy;

import com.smartstudy.controllers.MainController;
import com.smartstudy.database.DatabaseManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {
    @Override
    public void start(Stage stage) {
        try {
            DatabaseManager database = new DatabaseManager();
            database.initialize();
            MainController controller = new MainController(database);
            Scene scene = new Scene(controller, 1120, 760);
            var stylesheet = getClass().getResource("/styles.css");
            if (stylesheet != null) {
                scene.getStylesheets().add(stylesheet.toExternalForm());
            }
            stage.setTitle("Smart Study");
            stage.setMinWidth(820);
            stage.setMinHeight(620);
            stage.setScene(scene);
            stage.show();
        } catch (Exception exception) {
            throw new IllegalStateException("Smart Study could not start: " + exception.getMessage(), exception);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
