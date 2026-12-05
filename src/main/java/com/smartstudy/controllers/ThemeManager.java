package com.smartstudy.controllers;

import javafx.scene.Node;
import javafx.scene.control.Dialog;

import java.util.prefs.Preferences;

public final class ThemeManager {
    private static final String DARK_MODE_KEY = "darkMode";
    private static final Preferences PREFERENCES = Preferences.userNodeForPackage(ThemeManager.class);

    private ThemeManager() {
    }

    public static boolean isDarkMode() {
        return PREFERENCES.getBoolean(DARK_MODE_KEY, false);
    }

    public static void toggle() {
        PREFERENCES.putBoolean(DARK_MODE_KEY, !isDarkMode());
    }

    public static void apply(Node node) {
        if (isDarkMode()) {
            if (!node.getStyleClass().contains("dark-mode")) node.getStyleClass().add("dark-mode");
        } else {
            node.getStyleClass().remove("dark-mode");
        }
    }

    public static void styleDialog(Dialog<?> dialog) {
        var stylesheet = ThemeManager.class.getResource("/styles.css");
        if (stylesheet != null && !dialog.getDialogPane().getStylesheets().contains(stylesheet.toExternalForm())) {
            dialog.getDialogPane().getStylesheets().add(stylesheet.toExternalForm());
        }
        apply(dialog.getDialogPane());
    }
}
