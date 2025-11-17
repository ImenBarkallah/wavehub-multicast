package Multicast;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.Parent;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * WaveHub Server - Multicast Broadcaster with Dark/Light Mode Toggle
 */
public class ServerMulticast extends Application {

    // Network Configuration
    private static final String MULTICAST_ADDRESS = "230.0.0.1";
    private static final int MULTICAST_PORT = 4446;

    // Theme  - Dark Mode
    private String BG_PRIMARY = "#0F172A";
    private String BG_SECONDARY = "#1E293B";
    private String BG_CARD = "#1E293B";
    private String BG_HOVER = "#334155";
    private String TEXT_PRIMARY = "#F1F5F9";
    private String TEXT_SECONDARY = "#94A3B8";
    private String ACCENT_BLUE = "#3B82F6";
    private String ACCENT_PURPLE = "#8B5CF6";
    private String SUCCESS_GREEN = "#10B981";
    private String ERROR_RED = "#EF4444";
    private String WARNING_ORANGE = "#F59E0B";
    private String BORDER_COLOR = "#334155";

    private boolean isDarkMode = true;
    private BorderPane root;
    private Scene scene;
    private Stage mainStage;

    // UI Components
    private TextArea logArea;
    private TextArea activityLogViewer;
    private FlowPane imageGallery;
    private TextField messageField;
    private Button sendButton;
    private Button sendImageButton;
    private Label statusLabel;
    private Label statsLabel;
    private Label serverStatusLabel;
    private Button clearLogsButton;
    private Button exportLogsButton;
    private Button clearServerLogButton;
    private Button themeToggleButton;

    // Network State
    private MulticastSocket multicastSocket;
    private InetAddress group;
    private boolean isServerRunning = false;

    // Statistics
    private int messageCount = 0;
    private int imageCount = 0;
    private int packetsSent = 0;
    private SimpleDateFormat timeFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    // Log Storage
    private List<String> logEntries = new ArrayList<>();
    
    // Image Preview
    private Popup imagePreviewPopup;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        mainStage = stage;
        stage.initStyle(StageStyle.DECORATED);
        stage.setTitle("WaveHub - Broadcaster");
        stage.setMinWidth(1200);
        stage.setMinHeight(800);
        stage.setResizable(true);
        stage.setMaximized(false);
        stage.setAlwaysOnTop(false);
        stage.setIconified(false);

        root = new BorderPane();
        root.setStyle("-fx-background-color: " + BG_PRIMARY + ";");

        root.setTop(createHeader());

        // Main Content - Better Layout
        VBox mainContent = new VBox(15);
        mainContent.setPadding(new Insets(15));
        
        // Top Row: Server Log (left) and Activity Log (right)
        HBox topRow = new HBox(15);
        VBox serverLogPanel = createLogSection();
        HBox.setHgrow(serverLogPanel, Priority.ALWAYS);
        
        VBox activityLogPanel = createActivityLogSection();
        HBox.setHgrow(activityLogPanel, Priority.ALWAYS);
        
        topRow.getChildren().addAll(serverLogPanel, activityLogPanel);
        
        // Second Row: Broadcast full width
        VBox broadcastPanel = createControlsSection(stage);
        
        // Bottom Row: Gallery full width
        VBox galleryPanel = createGallerySection();
        VBox.setVgrow(galleryPanel, Priority.ALWAYS);
        
        mainContent.getChildren().addAll(topRow, broadcastPanel, galleryPanel);
        root.setCenter(mainContent);

        root.setBottom(createStatusBar());

        scene = new Scene(root, 1500, 900);
        stage.setScene(scene);
        
        stage.setOnCloseRequest(e -> {
            stopServer();
            Platform.exit();
            System.exit(0);
        });
        
        stage.show();
        stage.toFront();
        stage.requestFocus();

        startServer();
    }

    private HBox createHeader() {
        HBox header = new HBox(20);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(20, 30, 20, 30));
        header.setStyle("-fx-background-color: " + BG_SECONDARY + ";" +
                       "-fx-border-color: " + BORDER_COLOR + ";" +
                       "-fx-border-width: 0 0 1 0;");

        // Logo/Icon
        Label iconLabel = new Label("🌊");
        iconLabel.setFont(Font.font(32));
        iconLabel.setStyle("-fx-text-fill: " + ACCENT_BLUE + ";");

        Label title = new Label("WaveHub");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 26));
        title.setStyle("-fx-text-fill: " + TEXT_PRIMARY + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox statsBox = new VBox(8);
        statsBox.setAlignment(Pos.CENTER_RIGHT);
        
        statsLabel = new Label("Messages: 0 | Images: 0 | Packets: 0");
        statsLabel.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 12));
        statsLabel.setStyle("-fx-text-fill: " + TEXT_SECONDARY + ";");

        statusLabel = new Label("● Starting...");
        statusLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
        statusLabel.setStyle("-fx-text-fill: " + WARNING_ORANGE + ";");

        // Theme Toggle Button
        themeToggleButton = createIconButton("🌙", ACCENT_PURPLE, e -> toggleTheme());

        statsBox.getChildren().addAll(statsLabel, statusLabel);
        header.getChildren().addAll(iconLabel, title, spacer, statsBox, themeToggleButton);

        return header;
    }

    private VBox createControlsSection(Stage stage) {
        VBox section = new VBox(12);
        section.setStyle(getCardStyle());
        section.setPadding(new Insets(20));

        Label title = new Label("📨 Broadcast");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        title.setStyle("-fx-text-fill: " + getTitleColor() + ";");

        HBox controls = new HBox(10);
        controls.setAlignment(Pos.CENTER);

        messageField = new TextField();
        messageField.setPromptText("Enter message...");
        messageField.setStyle(getInputStyle());
        HBox.setHgrow(messageField, Priority.ALWAYS);

        sendButton = createIconButton("📤", ACCENT_BLUE, e -> sendText());
        sendImageButton = createIconButton("🖼", SUCCESS_GREEN, e -> sendImage(stage));

        messageField.setOnAction(e -> sendText());

        controls.getChildren().addAll(messageField, sendButton, sendImageButton);
        section.getChildren().addAll(title, controls);

        return section;
    }

    private VBox createLogSection() {
        VBox section = new VBox(12);
        section.setStyle(getCardStyle());
        section.setPadding(new Insets(20));
        VBox.setVgrow(section, Priority.ALWAYS);

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("📜 Server Log");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        title.setStyle("-fx-text-fill: " + getTitleColor() + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        clearServerLogButton = createIconButton("🗑", WARNING_ORANGE, e -> {
            logArea.clear();
            addLog("INFO", "Server log cleared by user");
        });

        header.getChildren().addAll(title, spacer, clearServerLogButton);

        logArea = new TextArea();
        logArea.setEditable(false);
        logArea.setWrapText(true);
        logArea.setStyle(getTextAreaStyle());
        VBox.setVgrow(logArea, Priority.ALWAYS);

        section.getChildren().addAll(header, logArea);
        return section;
    }

    private VBox createGallerySection() {
        VBox section = new VBox(12);
        section.setStyle(getCardStyle());
        section.setPadding(new Insets(20));
        HBox.setHgrow(section, Priority.ALWAYS);

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("🖼 Gallery");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        title.setStyle("-fx-text-fill: " + getTitleColor() + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button clearButton = createIconButton("🗑", ERROR_RED, e -> {
            imageGallery.getChildren().clear();
            addLog("INFO", "Image gallery cleared");
        });

        header.getChildren().addAll(title, spacer, clearButton);

        imageGallery = new FlowPane(10, 10);
        imageGallery.setPadding(new Insets(12));
        imageGallery.setStyle("-fx-background-color: " + BG_PRIMARY + ";");
        imageGallery.setPrefHeight(350);

        ScrollPane scroll = new ScrollPane(imageGallery);
        scroll.setFitToWidth(true);
        scroll.setStyle(getScrollPaneStyle());
        VBox.setVgrow(scroll, Priority.ALWAYS);

        section.getChildren().addAll(header, scroll);
        return section;
    }

    private VBox createActivityLogSection() {
        VBox section = new VBox(12);
        section.setStyle(getCardStyle());
        section.setPadding(new Insets(20));

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("📋 Activity Log");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        title.setStyle("-fx-text-fill: " + getTitleColor() + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        clearLogsButton = createIconButton("🗑", WARNING_ORANGE, e -> clearLogs());
        exportLogsButton = createIconButton("💾", ACCENT_BLUE, e -> exportLogs());

        header.getChildren().addAll(title, spacer, clearLogsButton, exportLogsButton);

        activityLogViewer = new TextArea();
        activityLogViewer.setEditable(false);
        activityLogViewer.setWrapText(true);
        activityLogViewer.setStyle(getTextAreaStyle() + 
                                  "-fx-font-family: 'Consolas', 'Monaco', 'Courier New', monospace;" +
                                  "-fx-font-size: 11px;");
        VBox.setVgrow(activityLogViewer, Priority.ALWAYS);

        section.getChildren().addAll(header, activityLogViewer);
        return section;
    }

    private HBox createStatusBar() {
        HBox statusBar = new HBox(15);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(12, 25, 12, 25));
        statusBar.setStyle("-fx-background-color: " + BG_SECONDARY + ";" +
                          "-fx-border-color: " + BORDER_COLOR + ";" +
                          "-fx-border-width: 1 0 0 0;");

        serverStatusLabel = new Label("● Server: Starting...");
        serverStatusLabel.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 12));
        serverStatusLabel.setStyle("-fx-text-fill: " + WARNING_ORANGE + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label addressLabel = new Label("Broadcasting: " + MULTICAST_ADDRESS + ":" + MULTICAST_PORT);
        addressLabel.setFont(Font.font("Segoe UI", 11));
        addressLabel.setStyle("-fx-text-fill: " + TEXT_SECONDARY + ";");

        statusBar.getChildren().addAll(serverStatusLabel, spacer, addressLabel);
        return statusBar;
    }

    private Button createIconButton(String icon, String color, javafx.event.EventHandler<javafx.event.ActionEvent> handler) {
        Button btn = new Button(icon);
        btn.setStyle("-fx-background-color: " + color + ";" +
                    "-fx-text-fill: white;" +
                    "-fx-font-size: 16px;" +
                    "-fx-background-radius: 8;" +
                    "-fx-cursor: hand;" +
                    "-fx-padding: 8 12;" +
                    "-fx-min-width: 40;" +
                    "-fx-min-height: 40;");
        btn.setTooltip(new Tooltip(getTooltipText(icon)));
        btn.setOnAction(handler);
        btn.setOnMouseEntered(e -> btn.setStyle("-fx-background-color: " + color + ";" +
                                               "-fx-text-fill: white;" +
                                               "-fx-font-size: 16px;" +
                                               "-fx-background-radius: 8;" +
                                               "-fx-cursor: hand;" +
                                               "-fx-padding: 8 12;" +
                                               "-fx-min-width: 40;" +
                                               "-fx-min-height: 40;" +
                                               "-fx-opacity: 0.85;"));
        btn.setOnMouseExited(e -> btn.setStyle("-fx-background-color: " + color + ";" +
                                              "-fx-text-fill: white;" +
                                              "-fx-font-size: 16px;" +
                                              "-fx-background-radius: 8;" +
                                              "-fx-cursor: hand;" +
                                              "-fx-padding: 8 12;" +
                                              "-fx-min-width: 40;" +
                                              "-fx-min-height: 40;"));
        return btn;
    }

    private String getTooltipText(String icon) {
        switch(icon) {
            case "🌙": return "Switch to Light Mode";
            case "☀️": return "Switch to Dark Mode";
            case "📤": return "Send Message";
            case "🖼": return "Send Image";
            case "🗑": return "Clear";
            case "💾": return "Export";
            default: return "";
        }
    }

    private void toggleTheme() {
        isDarkMode = !isDarkMode;
        
        if (isDarkMode) {
            // Dark Mode
            BG_PRIMARY = "#0F172A";
            BG_SECONDARY = "#1E293B";
            BG_CARD = "#1E293B";
            BG_HOVER = "#334155";
            TEXT_PRIMARY = "#F1F5F9";
            TEXT_SECONDARY = "#94A3B8";
            BORDER_COLOR = "#334155";
            themeToggleButton.setText("🌙");
            themeToggleButton.setTooltip(new Tooltip("Switch to Light Mode"));
        } else {
            // Light Mode
            BG_PRIMARY = "#F1F5F9";
            BG_SECONDARY = "#FFFFFF";
            BG_CARD = "#FFFFFF";
            BG_HOVER = "#E2E8F0";
            TEXT_PRIMARY = "#0F172A";
            TEXT_SECONDARY = "#475569";
            BORDER_COLOR = "#CBD5E1";
            themeToggleButton.setText("☀️");
            themeToggleButton.setTooltip(new Tooltip("Switch to Dark Mode"));
        }
        
        applyTheme();
    }

    private void applyTheme() {
        Platform.runLater(() -> {
            // Preserve content and state before recreating panels
            String logContent = logArea != null ? logArea.getText() : "";
            String activityLogContent = activityLogViewer != null ? activityLogViewer.getText() : "";
            String messageFieldContent = messageField != null ? messageField.getText() : "";
            boolean serverWasRunning = isServerRunning;
            
            root.setStyle("-fx-background-color: " + BG_PRIMARY + ";");
            root.setTop(createHeader());
            root.setBottom(createStatusBar());
            
            // Restore server status after recreating status bar
            updateServerStatus(serverWasRunning);
            if (serverWasRunning) {
                statusLabel.setText("● Online");
                statusLabel.setStyle("-fx-text-fill: " + SUCCESS_GREEN + ";");
            }
            
            // Recreate panels with updated styles and colors
            VBox mainContent = new VBox(15);
            mainContent.setPadding(new Insets(15));
            
            // Top Row: Server Log (left) and Activity Log (right)
            HBox topRow = new HBox(15);
            VBox serverLogPanel = createLogSection();
            HBox.setHgrow(serverLogPanel, Priority.ALWAYS);
            if (!logContent.isEmpty()) {
                logArea.setText(logContent);
            }
            
            VBox activityLogPanel = createActivityLogSection();
            HBox.setHgrow(activityLogPanel, Priority.ALWAYS);
            if (!activityLogContent.isEmpty()) {
                activityLogViewer.setText(activityLogContent);
            }
            topRow.getChildren().addAll(serverLogPanel, activityLogPanel);
            
            // Second Row: Broadcast full width
            VBox broadcastPanel = createControlsSection(mainStage);
            if (!messageFieldContent.isEmpty()) {
                messageField.setText(messageFieldContent);
            }
            
            // Bottom Row: Gallery full width
            VBox galleryPanel = createGallerySection();
            VBox.setVgrow(galleryPanel, Priority.ALWAYS);
            
            mainContent.getChildren().addAll(topRow, broadcastPanel, galleryPanel);
            root.setCenter(mainContent);
        });
    }
    
    private void updatePanelStyles(Parent parent) {
        if (parent instanceof VBox || parent instanceof HBox) {
            if (parent.getStyleClass().isEmpty() && parent.getStyle().contains("background-color")) {
                parent.setStyle(getCardStyle());
            }
        }
        for (javafx.scene.Node node : parent.getChildrenUnmodifiable()) {
            if (node instanceof Parent) {
                updatePanelStyles((Parent) node);
            }
        }
    }

    private String getCardStyle() {
        return "-fx-background-color: " + BG_CARD + ";" +
               "-fx-background-radius: 8;" +
               "-fx-border-radius: 8;" +
               "-fx-border-color: " + BORDER_COLOR + ";" +
               "-fx-border-width: " + (isDarkMode ? "1" : "2") + ";";
    }

    private String getTextAreaStyle() {
        return "-fx-background-color: " + BG_PRIMARY + ";" +
               "-fx-control-inner-background: " + BG_PRIMARY + ";" +
               "-fx-text-fill: " + TEXT_PRIMARY + ";" +
               "-fx-background-radius: 6;" +
               "-fx-border-radius: 6;" +
               "-fx-border-color: " + BORDER_COLOR + ";" +
               "-fx-border-width: " + (isDarkMode ? "1" : "2") + ";" +
               "-fx-padding: 10;";
    }

    private String getInputStyle() {
        return "-fx-background-color: " + BG_PRIMARY + ";" +
               "-fx-text-fill: " + TEXT_PRIMARY + ";" +
               "-fx-font-size: 13px;" +
               "-fx-background-radius: 6;" +
               "-fx-border-radius: 6;" +
               "-fx-border-color: " + BORDER_COLOR + ";" +
               "-fx-border-width: " + (isDarkMode ? "1" : "2") + ";" +
               "-fx-padding: 10 15;";
    }

    private String getScrollPaneStyle() {
        return "-fx-background: " + BG_PRIMARY + ";" +
               "-fx-background-color: " + BG_PRIMARY + ";" +
               "-fx-border-color: " + BORDER_COLOR + ";" +
               "-fx-border-width: " + (isDarkMode ? "1" : "2") + ";" +
               "-fx-border-radius: 6;";
    }

    private String getTitleColor() {
        return isDarkMode ? TEXT_PRIMARY : ACCENT_BLUE;
    }

    private void startServer() {
        try {
            group = InetAddress.getByName(MULTICAST_ADDRESS);
            multicastSocket = new MulticastSocket();
            isServerRunning = true;

            Platform.runLater(() -> {
                updateServerStatus(true);
                statusLabel.setText("● Online");
                statusLabel.setStyle("-fx-text-fill: " + SUCCESS_GREEN + ";");
            });

            addLog("SUCCESS", "Server started on " + MULTICAST_ADDRESS + ":" + MULTICAST_PORT);
            appendText("✅ Server started successfully");

        } catch (IOException e) {
            addLog("ERROR", "Server startup failed: " + e.getMessage());
            showError("Startup Error", 
                     "Failed to start multicast server:\n" + e.getMessage());
            Platform.runLater(() -> {
                updateServerStatus(false);
            });
        }
    }

    private void stopServer() {
        try {
            if (multicastSocket != null) {
                multicastSocket.close();
            }
            isServerRunning = false;
            addLog("INFO", "Server stopped");
            appendText("🛑 Server stopped");
            Platform.runLater(() -> {
                updateServerStatus(false);
            });
        } catch (Exception e) {
            addLog("ERROR", "Error stopping server: " + e.getMessage());
        }
    }

    private void sendText() {
        if (!isServerRunning) {
            showWarning("Server Offline", "Server is not running. Please restart the server.");
            return;
        }

        String message = messageField.getText().trim();
        if (message.isEmpty()) {
            showWarning("Empty Message", "Please enter a message to broadcast.");
            return;
        }

        try {
            sendPacket("TEXT:" + message);
            messageCount++;
            packetsSent++;
            updateStats();
            appendText("📢 Message broadcasted: " + message);
            addLog("MESSAGE", "Text message sent: " + message);
            messageField.clear();
        } catch (Exception e) {
            showError("Send Error", "Failed to send message: " + e.getMessage());
            addLog("ERROR", "Send failed: " + e.getMessage());
        }
    }

    private void sendImage(Stage stage) {
        if (!isServerRunning) {
            showWarning("Server Offline", "Server is not running. Please restart the server.");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Image");
        fileChooser.getExtensionFilters().add(
            new FileChooser.ExtensionFilter("Images", "*.jpg", "*.png", "*.jpeg", "*.gif", "*.webp")
        );

        File file = fileChooser.showOpenDialog(stage);
        if (file == null) {
            return;
        }

        try {
            byte[] imageBytes = Files.readAllBytes(file.toPath());
            
            if (imageBytes.length == 0) {
                showError("Invalid File", "Selected file is empty.");
                return;
            }

            addLog("IMAGE", "Starting image broadcast: " + file.getName() + " (" + (imageBytes.length / 1024) + " KB)");
            sendPacket("IMAGE_START:" + file.getName());

            int chunkSize = 60000;
            int chunkCount = 0;
            for (int i = 0; i < imageBytes.length; i += chunkSize) {
                int end = Math.min(imageBytes.length, i + chunkSize);
                byte[] chunk = Arrays.copyOfRange(imageBytes, i, end);
                
                DatagramPacket packet = new DatagramPacket(chunk, chunk.length, group, MULTICAST_PORT);
                multicastSocket.send(packet);
                packetsSent++;
                chunkCount++;
                
                Thread.sleep(5);
            }

            sendPacket("IMAGE_END");
            packetsSent++;
            imageCount++;
            updateStats();
            
            appendText("🖼 Image broadcasted: " + file.getName() + " (" + chunkCount + " chunks)");
            addLog("IMAGE", "Image broadcasted successfully: " + file.getName() + 
                   " (" + (imageBytes.length / 1024) + " KB, " + chunkCount + " packets)");

            Platform.runLater(() -> {
                try {
                    Image image = new Image(file.toURI().toString());
                    ImageView imgView = new ImageView(image);
                    imgView.setFitWidth(100);
                    imgView.setFitHeight(100);
                    imgView.setPreserveRatio(true);
                    imgView.setSmooth(true);

                    VBox card = new VBox(4);
                    card.setAlignment(Pos.CENTER);
                    card.setPadding(new Insets(8));
                    card.setPrefWidth(120);
                    card.setPrefHeight(130);
                    card.setMaxWidth(120);
                    card.setMaxHeight(130);
                    card.setStyle("-fx-background-color: " + BG_CARD + ";" +
                                 "-fx-background-radius: 6;" +
                                 "-fx-border-color: " + BORDER_COLOR + ";" +
                                 "-fx-border-width: 1;" +
                                 "-fx-border-radius: 6;" +
                                 "-fx-cursor: hand;");

                    Label fileName = new Label(file.getName());
                    fileName.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 9));
                    fileName.setStyle("-fx-text-fill: " + TEXT_SECONDARY + ";");
                    fileName.setMaxWidth(100);
                    fileName.setWrapText(true);
                    fileName.setAlignment(Pos.CENTER);
                    
                    card.setOnMouseEntered(e -> {
                        card.setStyle("-fx-background-color: " + BG_HOVER + ";" +
                                     "-fx-background-radius: 6;" +
                                     "-fx-border-color: " + ACCENT_BLUE + ";" +
                                     "-fx-border-width: 2;" +
                                     "-fx-border-radius: 6;" +
                                     "-fx-cursor: hand;");
                        card.setScaleX(1.05);
                        card.setScaleY(1.05);
                        showImagePreview(image, card, e.getScreenX(), e.getScreenY());
                    });
                    card.setOnMouseExited(e -> {
                        card.setStyle("-fx-background-color: " + BG_CARD + ";" +
                                     "-fx-background-radius: 6;" +
                                     "-fx-border-color: " + BORDER_COLOR + ";" +
                                     "-fx-border-width: 1;" +
                                     "-fx-border-radius: 6;" +
                                     "-fx-cursor: hand;");
                        card.setScaleX(1.0);
                        card.setScaleY(1.0);
                        hideImagePreview();
                    });

                    card.getChildren().addAll(imgView, fileName);
                    imageGallery.getChildren().add(card);
                } catch (Exception ex) {
                    addLog("ERROR", "Error displaying image: " + ex.getMessage());
                }
            });

        } catch (Exception e) {
            showError("Send Error", "Failed to send image: " + e.getMessage());
            addLog("ERROR", "Image send failed: " + e.getMessage());
        }
    }

    private void sendPacket(String msg) throws IOException {
        byte[] data = msg.getBytes();
        DatagramPacket packet = new DatagramPacket(data, data.length, group, MULTICAST_PORT);
        multicastSocket.send(packet);
        addLog("PACKET", "Packet sent (" + data.length + " bytes): " + 
               (msg.length() > 50 ? msg.substring(0, 50) + "..." : msg));
    }

    private void updateStats() {
        Platform.runLater(() -> 
            statsLabel.setText("Messages: " + messageCount + " | Images: " + imageCount + " | Packets: " + packetsSent));
    }

    private void updateServerStatus(boolean running) {
        if (running) {
            serverStatusLabel.setText("● Server: Online");
            serverStatusLabel.setStyle("-fx-text-fill: " + SUCCESS_GREEN + ";");
        } else {
            serverStatusLabel.setText("● Server: Offline");
            serverStatusLabel.setStyle("-fx-text-fill: " + ERROR_RED + ";");
        }
    }

    private void appendText(String msg) {
        Platform.runLater(() -> {
            String timestamp = "[" + timeFormat.format(new Date()) + "]";
            logArea.appendText(timestamp + " " + msg + "\n");
            logArea.setScrollTop(Double.MAX_VALUE);
        });
    }

    private void addLog(String level, String message) {
        String timestamp = timeFormat.format(new Date());
        String logEntry = String.format("[%s] [%s] %s", timestamp, level, message);
        
        logEntries.add(logEntry);
        
        Platform.runLater(() -> {
            activityLogViewer.appendText(logEntry + "\n");
            activityLogViewer.setScrollTop(Double.MAX_VALUE);
        });
    }

    private void clearLogs() {
        logEntries.clear();
        activityLogViewer.clear();
        addLog("INFO", "Activity logs cleared by user");
    }

    private void exportLogs() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Export Logs");
        fileChooser.setInitialFileName("wavehub_server_logs_" + 
            new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".txt");
        fileChooser.getExtensionFilters().add(
            new FileChooser.ExtensionFilter("Text Files", "*.txt")
        );

        File file = fileChooser.showSaveDialog(null);
        if (file != null) {
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                for (String entry : logEntries) {
                    writer.println(entry);
                }
                showInfo("Export Successful", 
                        "Logs exported to:\n" + file.getAbsolutePath());
                addLog("INFO", "Logs exported to " + file.getAbsolutePath());
            } catch (IOException e) {
                showError("Export Error", "Failed to export logs: " + e.getMessage());
                addLog("ERROR", "Export failed: " + e.getMessage());
            }
        }
    }

    private void showInfo(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.getDialogPane().setStyle("-fx-background-color: " + BG_SECONDARY + ";");
            alert.showAndWait();
        });
    }

    private void showWarning(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.getDialogPane().setStyle("-fx-background-color: " + BG_SECONDARY + ";");
            alert.showAndWait();
        });
    }

    private void showError(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.getDialogPane().setStyle("-fx-background-color: " + BG_SECONDARY + ";");
            alert.showAndWait();
        });
    }
    
    private void showImagePreview(Image image, javafx.scene.Node source, double screenX, double screenY) {
        Platform.runLater(() -> {
            if (imagePreviewPopup != null) {
                imagePreviewPopup.hide();
            }
            
            imagePreviewPopup = new Popup();
            imagePreviewPopup.setAutoHide(true);
            
            ImageView previewView = new ImageView(image);
            previewView.setPreserveRatio(true);
            
            double previewWidth = Math.min(400, image.getWidth());
            double previewHeight = Math.min(400, image.getHeight());
            
            if (image.getWidth() > previewWidth || image.getHeight() > previewHeight) {
                double scale = Math.min(previewWidth / image.getWidth(), previewHeight / image.getHeight());
                previewView.setFitWidth(image.getWidth() * scale);
                previewView.setFitHeight(image.getHeight() * scale);
            } else {
                previewView.setFitWidth(image.getWidth());
                previewView.setFitHeight(image.getHeight());
            }
            
            VBox previewContainer = new VBox(8);
            previewContainer.setAlignment(Pos.CENTER);
            previewContainer.setPadding(new Insets(12));
            previewContainer.setStyle("-fx-background-color: " + BG_CARD + ";" +
                                    "-fx-background-radius: 8;" +
                                    "-fx-border-color: " + ACCENT_BLUE + ";" +
                                    "-fx-border-width: 2;" +
                                    "-fx-border-radius: 8;" +
                                    "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 10, 0, 0, 2);");
            
            Label sizeLabel = new Label((int)image.getWidth() + " × " + (int)image.getHeight() + " px");
            sizeLabel.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 10));
            sizeLabel.setStyle("-fx-text-fill: " + TEXT_SECONDARY + ";");
            
            previewContainer.getChildren().addAll(previewView, sizeLabel);
            imagePreviewPopup.getContent().add(previewContainer);
            
            Window window = source.getScene().getWindow();
            imagePreviewPopup.show(window, screenX + 20, screenY - previewView.getFitHeight() / 2);
        });
    }
    
    private void hideImagePreview() {
        Platform.runLater(() -> {
            if (imagePreviewPopup != null) {
                imagePreviewPopup.hide();
                imagePreviewPopup = null;
            }
        });
    }
}
