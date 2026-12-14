package com.gridlock;

import com.gridlock.ui.MainWindow;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {
    @Override
    public void start(Stage primaryStage) {
        MainWindow root = new MainWindow();
        Scene scene = new Scene(root, 1020, 620);
        primaryStage.setTitle("GRIDLOCK — Traffic Network & Signal Simulator");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}