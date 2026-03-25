
package Harmonize;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.Random;

public class HarmonizeFx extends Application {

    private StackPane root;
    private Arc progressArc;
    private Label percentLabel, codeDisplay, fileNameLabel;
    private ListView<String> historyList;
    
    private final String DB_URL = "jdbc:mysql://localhost:3306/harmonize_db";
    private final String DB_USER = "root";
    private final String DB_PASS = "rohit123@";
    private final int TCP_PORT = 8888;
    private final String CYAN = "#00F2FF", CARD_BG = "#15191C";

    @Override
    public void start(Stage stage) {
        root = new StackPane();
        root.setStyle("-fx-background-color: #0B0E11;");
        showLogin();
        Scene scene = new Scene(root, 1150, 850);
        stage.setScene(scene);
        stage.setTitle("Harmonizze P2P");
        stage.show();
    }

    // --- DATABASE OPERATIONS ---
    private boolean handleDbAuth(String u, String p, boolean isSignup) {
        String sql = isSignup ? "INSERT INTO users (username, password) VALUES (?, ?)" 
                              : "SELECT * FROM users WHERE username = ? AND password = ?";
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, u);
            pstmt.setString(2, p);
            if (isSignup) {
                pstmt.executeUpdate();
                return true;
            } else {
                return pstmt.executeQuery().next();
            }
        } catch (SQLException e) {
            System.err.println("DB Auth Error: " + e.getMessage());
            return false;
        }
    }

    private boolean handlePasswordReset(String u, String newPass) {
        String sql = "UPDATE users SET password = ? WHERE username = ?";
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newPass);
            pstmt.setString(2, u);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Reset Error: " + e.getMessage());
            return false;
        }
    }

    private void logTransfer(String name, String status) {
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             PreparedStatement pstmt = conn.prepareStatement("INSERT INTO transfers (file_name, status, timestamp) VALUES (?, ?, NOW())")) {
            pstmt.setString(1, name);
            pstmt.setString(2, status);
            pstmt.executeUpdate();
            Platform.runLater(() -> historyList.getItems().add(0, "[" + status + "] " + name));
        } catch (Exception e) { System.err.println("Log Failed: " + e.getMessage()); }
    }

    // --- AUTH VIEWS ---
    private void showLogin() {
        VBox box = createAuthCard("SYSTEM LOGIN");
        TextField u = createInput("Username");
        PasswordField p = (PasswordField) createInput("Password", true);
        Button btn = createBtn("LOGIN", CYAN);
        
        btn.setOnAction(_ -> {
            if (handleDbAuth(u.getText(), p.getText(), false)) showDashboard();
            else new Alert(Alert.AlertType.ERROR, "Invalid Credentials").show();
        });

        Hyperlink s = new Hyperlink("Create Account"); s.setOnAction(_ -> showSignup());
        Hyperlink r = new Hyperlink("Forgot Password?"); r.setOnAction(_ -> showReset());
        box.getChildren().addAll(u, p, btn, s, r);
        root.getChildren().setAll(box);
    }

    private void showSignup() {
        VBox box = createAuthCard("NEW USER");
        TextField u = createInput("New Username");
        PasswordField p = (PasswordField) createInput("New Password", true);
        Button btn = createBtn("REGISTER", "#10B981");
        btn.setOnAction(_ -> {
            if (handleDbAuth(u.getText(), p.getText(), true)) {
                new Alert(Alert.AlertType.INFORMATION, "Success! Please Login.").show();
                showLogin();
            }
        });
        Hyperlink b = new Hyperlink("Back"); b.setOnAction(_ -> showLogin());
        box.getChildren().addAll(u, p, btn, b);
        root.getChildren().setAll(box);
    }

    private void showReset() {
        VBox box = createAuthCard("PASSWORD RECOVERY");
        TextField u = createInput("Confirm Username");
        PasswordField p1 = (PasswordField) createInput("New Password", true);
        PasswordField p2 = (PasswordField) createInput("Confirm New Password", true);
        
        Button btn = createBtn("RESET PASSWORD", "#F59E0B");
        btn.setOnAction(_ -> {
            if (p1.getText().equals(p2.getText()) && !u.getText().isEmpty()) {
                if (handlePasswordReset(u.getText(), p1.getText())) {
                    new Alert(Alert.AlertType.INFORMATION, "Password Updated Successfully").show();
                    showLogin();
                } else {
                    new Alert(Alert.AlertType.ERROR, "User not found").show();
                }
            } else {
                new Alert(Alert.AlertType.ERROR, "Passwords do not match").show();
            }
        });

        Hyperlink b = new Hyperlink("Back to Login"); b.setOnAction(_ -> showLogin());
        box.getChildren().addAll(u, p1, p2, btn, b);
        root.getChildren().setAll(box);
    }

    // --- DASHBOARD (NO CHANGES) ---
    private void showDashboard() {
        VBox layout = new VBox(25); layout.setPadding(new Insets(30));
        HBox topCards = new HBox(25); HBox.setHgrow(topCards, Priority.ALWAYS);

        VBox pCard = createCard("STREAM INTEGRITY");
        Group g = new Group();
        Circle bg = new Circle(90, Color.TRANSPARENT); bg.setStroke(Color.web("#222")); bg.setStrokeWidth(12);
        progressArc = new Arc(0,0,90,90,90,0); progressArc.setFill(Color.TRANSPARENT);
        progressArc.setStroke(Color.web(CYAN)); progressArc.setStrokeWidth(12); progressArc.setStrokeLineCap(StrokeLineCap.ROUND);
        g.getChildren().addAll(bg, progressArc);
        StackPane arcContainer = new StackPane(g);
        percentLabel = new Label("0%"); percentLabel.setStyle("-fx-text-fill: white; -fx-font-size: 22;");
        arcContainer.getChildren().add(percentLabel);
        fileNameLabel = new Label("Ready"); fileNameLabel.setStyle("-fx-text-fill: #555;");
        pCard.getChildren().addAll(arcContainer, fileNameLabel);

        VBox cCard = createCard("COMMANDS");
        codeDisplay = new Label("----"); codeDisplay.setStyle("-fx-text-fill: " + CYAN + "; -fx-font-size: 40;");
        Button sBtn = createBtn("SEND FILE", CYAN);
        Button rBtn = createBtn("RECEIVE", "#3B82F6");
        sBtn.setOnAction(_ -> handleSend());
        rBtn.setOnAction(_ -> handleReceive());
        cCard.getChildren().addAll(codeDisplay, sBtn, rBtn);

        VBox hCard = createCard("HISTORY");
        historyList = new ListView<>();
        historyList.setStyle("-fx-background-color: #0D1117; -fx-control-inner-background: #0D1117; -fx-text-fill: white;");
        hCard.getChildren().add(historyList);

        HBox.setHgrow(pCard, Priority.ALWAYS); HBox.setHgrow(cCard, Priority.ALWAYS); HBox.setHgrow(hCard, Priority.ALWAYS);
        topCards.getChildren().addAll(pCard, cCard, hCard);
        layout.getChildren().add(topCards);
        root.getChildren().setAll(layout);
    }

    // --- FILE LOGIC (NO CHANGES) ---
    private void handleSend() {
        FileChooser fc = new FileChooser(); File file = fc.showOpenDialog(null);
        if (file == null) return;
        codeDisplay.setText(String.format("%04d", new Random().nextInt(10000)));
        fileNameLabel.setText("Broadcasting...");
        new Thread(() -> {
            try (ServerSocket ss = new ServerSocket(TCP_PORT); Socket s = ss.accept()) {
                DataOutputStream dos = new DataOutputStream(s.getOutputStream());
                FileInputStream fis = new FileInputStream(file);
                dos.writeUTF(file.getName()); dos.writeLong(file.length());
                byte[] b = new byte[8192]; int r; long t = 0;
                while ((r = fis.read(b)) != -1) {
                    dos.write(b, 0, r); t += r;
                    final double p = (double)t/file.length();
                    Platform.runLater(() -> { progressArc.setLength(-p*360); percentLabel.setText((int)(p*100)+"%"); });
                }
                fis.close(); logTransfer(file.getName(), "SENT");
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void handleReceive() {
        TextInputDialog tid = new TextInputDialog();
        tid.setHeaderText("Enter Peer Code");
        tid.showAndWait().ifPresent(_ -> {
            DirectoryChooser dc = new DirectoryChooser(); File dir = dc.showDialog(null);
            if (dir == null) return;
            new Thread(() -> {
                try (Socket s = new Socket("localhost", TCP_PORT)) {
                    DataInputStream dis = new DataInputStream(s.getInputStream());
                    String name = dis.readUTF(); long len = dis.readLong();
                    FileOutputStream fos = new FileOutputStream(new File(dir, name));
                    byte[] b = new byte[8192]; int r; long t = 0;
                    while (t < len && (r = dis.read(b)) != -1) {
                        fos.write(b, 0, r); t += r;
                        final double p = (double)t/len;
                        Platform.runLater(() -> { progressArc.setLength(-p*360); percentLabel.setText((int)(p*100)+"%"); });
                    }
                    fos.close(); logTransfer(name, "RCVD");
                } catch (Exception e) { e.printStackTrace(); }
            }).start();
        });
    }

    // --- HELPERS ---
    private VBox createAuthCard(String t) {
        VBox v = new VBox(20); v.setAlignment(Pos.CENTER); v.setPadding(new Insets(40)); v.setMaxSize(400, 500);
        v.setStyle("-fx-background-color: " + CARD_BG + "; -fx-background-radius: 20; -fx-border-color: #333;");
        Label l = new Label(t); l.setStyle("-fx-text-fill: white; -fx-font-size: 18;");
        v.getChildren().add(l); return v;
    }
    private VBox createCard(String t) {
        VBox v = new VBox(15); v.setAlignment(Pos.CENTER); v.setPadding(new Insets(20));
        v.setStyle("-fx-background-color: " + CARD_BG + "; -fx-background-radius: 15; -fx-border-color: #333;");
        Label l = new Label(t); l.setStyle("-fx-text-fill: #555; -fx-font-weight: bold;");
        v.getChildren().add(l); return v;
    }
    private TextField createInput(String p, boolean pass) {
        TextField t = pass ? new PasswordField() : new TextField(); t.setPromptText(p);
        t.setStyle("-fx-background-color: #0D1117; -fx-text-fill: white; -fx-border-color: #333; -fx-padding: 10;");
        t.setMaxWidth(250); return t;
    }
    private TextField createInput(String p) { return createInput(p, false); }
    private Button createBtn(String t, String c) {
        Button b = new Button(t);
        b.setStyle("-fx-background-color: transparent; -fx-text-fill: "+c+"; -fx-border-color: "+c+"; -fx-border-radius: 5; -fx-font-weight: bold; -fx-pref-width: 200;");
        return b;
    }
    public static void main(String[] args) { launch(args); }
}