package Harmonize;

import javafx.application.Application;

public class Launcher {
    public static void main(String[] args) {
        // This stops the crash on AMD Radeon / Intel graphics
        System.setProperty("prism.order", "sw");
        System.setProperty("prism.vsync", "false");

        // This launches the app without needing modules
        Application.launch(HarmonizeFx.class, args);
    }
}