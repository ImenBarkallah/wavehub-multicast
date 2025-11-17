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
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * WaveHub Client - Multicast Receiver with Dark/Light Mode Toggle
 */
public class ClientMulticast extends Application {

    // Network Configuration
    private static final String MULTICAST_ADDRESS = "172.20.10.2";
    private static final int MULTICAST_PORT = 4446;

    // Theme Colors - Dark Mode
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

    // UI Components
    private TextArea messageArea;
    private TextArea logViewer;
    private FlowPane imageGallery;
    private Label statusLabel;
    private Label statsLabel;
    private Label connectionStatusLabel;
    private Button clearLogsButton;
    private Button exportLogsButton;
    private Button themeToggleButton;

    // Network State
    private boolean isConnected = false;
    private MulticastSocket socket;
    private InetAddress group;

    // Image Reception State
    private boolean receivingImage = false;
    private ByteArrayOutputStream imageBuffer;

    // Statistics
    private int messageCount = 0;
    private int imageCount = 0;
    private int packetsReceived = 0;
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
        stage.initStyle(StageStyle.DECORATED);
        stage.setTitle("WaveHub - Receiver");
        stage.setMinWidth(1200);
        stage.setMinHeight(800);
        stage.setResizable(true);
        stage.setMaximized(false);
        stage.setAlwaysOnTop(false);
        stage.setIconified(false);

        root = new BorderPane();
        root.setStyle("-fx-background-color: " + BG_PRIMARY + ";");

        // Header
        root.setTop(createHeader());

        // Main Content - Better Layout
        VBox mainContent = new VBox(15);
        mainContent.setPadding(new Insets(15));
        
        // Top Row: Messages and Activity Log side by side
        HBox topRow = new HBox(15);
        VBox messagesPanel = createMessagesPanel();
        HBox.setHgrow(messagesPanel, Priority.ALWAYS);
        VBox logPanel = createLogPanel();
        HBox.setHgrow(logPanel, Priority.ALWAYS);
        topRow.getChildren().addAll(messagesPanel, logPanel);
        
        // Bottom Row: Gallery full width
        VBox galleryPanel = createGalleryPanel();
        VBox.setVgrow(galleryPanel, Priority.ALWAYS);
        
        mainContent.getChildren().addAll(topRow, galleryPanel);
        root.setCenter(mainContent);

        root.setBottom(createStatusBar());

        scene = new Scene(root, 1400, 900);
        stage.setScene(scene);
        
        stage.setOnCloseRequest(e -> {
            disconnect();
            Platform.exit();
            System.exit(0);
        });
        
        stage.show();
        stage.toFront();
        stage.requestFocus();

        connectToMulticast();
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

        statusLabel = new Label("● Disconnected");
        statusLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
        statusLabel.setStyle("-fx-text-fill: " + ERROR_RED + ";");

        // Theme Toggle Button
        themeToggleButton = createIconButton("🌙", ACCENT_PURPLE, e -> toggleTheme());

        statsBox.getChildren().addAll(statsLabel, statusLabel);
        header.getChildren().addAll(iconLabel, title, spacer, statsBox, themeToggleButton);

        return header;
    }

    private VBox createMessagesPanel() {
        VBox panel = new VBox(12);
        panel.setStyle(getCardStyle());
        panel.setPadding(new Insets(20));
        
        HBox titleBox = new HBox();
        titleBox.setAlignment(Pos.CENTER_LEFT);
        
        Label title = new Label("📨 Messages");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        title.setStyle("-fx-text-fill: " + getTitleColor() + ";");
        titleBox.getChildren().add(title);

        messageArea = new TextArea();
        messageArea.setEditable(false);
        messageArea.setWrapText(true);
        messageArea.setPrefHeight(300);
        messageArea.setStyle(getTextAreaStyle());

        panel.getChildren().addAll(titleBox, messageArea);
        return panel;
    }

    private VBox createGalleryPanel() {
        VBox panel = new VBox(12);
        panel.setStyle(getCardStyle());
        panel.setPadding(new Insets(20));

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("🖼 Images");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        title.setStyle("-fx-text-fill: " + getTitleColor() + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        
        Button clearButton = createIconButton("🗑", ERROR_RED, e -> {
            imageGallery.getChildren().clear();
            imageCount = 0;
            updateStats();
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

        panel.getChildren().addAll(header, scroll);
        return panel;
    }

    private VBox createLogPanel() {
        VBox panel = new VBox(12);
        panel.setStyle(getCardStyle());
        panel.setPadding(new Insets(20));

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

        logViewer = new TextArea();
        logViewer.setEditable(false);
        logViewer.setWrapText(true);
        logViewer.setPrefHeight(300);
        logViewer.setStyle(getTextAreaStyle() + 
                          "-fx-font-family: 'Consolas', 'Monaco', 'Courier New', monospace;" +
                          "-fx-font-size: 11px;");

        panel.getChildren().addAll(header, logViewer);
        return panel;
    }

    private HBox createStatusBar() {
        HBox statusBar = new HBox(15);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(12, 25, 12, 25));
        statusBar.setStyle("-fx-background-color: " + BG_SECONDARY + ";" +
                          "-fx-border-color: " + BORDER_COLOR + ";" +
                          "-fx-border-width: 1 0 0 0;");

        connectionStatusLabel = new Label("● Connection: Disconnected");
        connectionStatusLabel.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 12));
        connectionStatusLabel.setStyle("-fx-text-fill: " + ERROR_RED + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label addressLabel = new Label("Listening: " + MULTICAST_ADDRESS + ":" + MULTICAST_PORT);
        addressLabel.setFont(Font.font("Segoe UI", 11));
        addressLabel.setStyle("-fx-text-fill: " + TEXT_SECONDARY + ";");

        statusBar.getChildren().addAll(connectionStatusLabel, spacer, addressLabel);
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
            String messagesContent = messageArea != null ? messageArea.getText() : "";
            String logsContent = logViewer != null ? logViewer.getText() : "";
            boolean wasConnected = isConnected;
            
            root.setStyle("-fx-background-color: " + BG_PRIMARY + ";");
            root.setTop(createHeader());
            root.setBottom(createStatusBar());
            
            // Restore connection status after recreating status bar
            updateConnectionStatus(wasConnected);
            if (wasConnected) {
                statusLabel.setText("● Connected");
                statusLabel.setStyle("-fx-text-fill: " + SUCCESS_GREEN + ";");
            }
            
            // Recreate panels with updated styles and colors
            VBox mainContent = new VBox(15);
            mainContent.setPadding(new Insets(15));
            
            HBox topRow = new HBox(15);
            VBox messagesPanel = createMessagesPanel();
            HBox.setHgrow(messagesPanel, Priority.ALWAYS);
            if (!messagesContent.isEmpty()) {
                messageArea.setText(messagesContent);
            }
            
            VBox logPanel = createLogPanel();
            HBox.setHgrow(logPanel, Priority.ALWAYS);
            if (!logsContent.isEmpty()) {
                logViewer.setText(logsContent);
            }
            topRow.getChildren().addAll(messagesPanel, logPanel);
            
            VBox galleryPanel = createGalleryPanel();
            VBox.setVgrow(galleryPanel, Priority.ALWAYS);
            
            mainContent.getChildren().addAll(topRow, galleryPanel);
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

    private void connectToMulticast() {
        new Thread(() -> {
            try {
                socket = new MulticastSocket(MULTICAST_PORT);
                group = InetAddress.getByName(MULTICAST_ADDRESS);
                socket.joinGroup(group);
                
                isConnected = true;
                
                Platform.runLater(() -> {
                    updateConnectionStatus(true);
                    statusLabel.setText("● Connected");
                    statusLabel.setStyle("-fx-text-fill: " + SUCCESS_GREEN + ";");
                });
                
                addLog("SUCCESS", "Connected to multicast group " + MULTICAST_ADDRESS + ":" + MULTICAST_PORT);
                appendMessage("✅ Connected to multicast group");
                
                receiveMessages();
                
            } catch (IOException e) {
                Platform.runLater(() -> {
                    updateConnectionStatus(false);
                    showError("Connection Error", 
                             "Failed to connect to multicast group:\n" + e.getMessage());
                });
                addLog("ERROR", "Connection failed: " + e.getMessage());
            }
        }).start();
    }

    private void disconnect() {
        if (isConnected && socket != null) {
            try {
                isConnected = false;
                socket.leaveGroup(group);
                socket.close();
                addLog("INFO", "Disconnected from multicast group");
            } catch (IOException e) {
                addLog("ERROR", "Error during disconnect: " + e.getMessage());
            }
        }
    }

    private void receiveMessages() {
        try {
            byte[] buffer = new byte[65535];
            
            while (isConnected && !socket.isClosed()) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                
                packetsReceived++;
                updateStats();
                
                String data = new String(packet.getData(), 0, packet.getLength());
                addLog("PACKET", "Received packet (" + packet.getLength() + " bytes)");
                
                if (data.startsWith("TEXT:")) {
                    String message = data.substring(5);
                    messageCount++;
                    updateStats();
                    appendMessage("💬 " + message);
                    addLog("MESSAGE", "Text message received: " + message);
                    
                } else if (data.startsWith("IMAGE_START:")) {
                    imageBuffer = new ByteArrayOutputStream();
                    receivingImage = true;
                    String imageName = data.substring(12);
                    appendMessage("🖼 Receiving image: " + imageName);
                    addLog("IMAGE", "Starting image reception: " + imageName);
                    
                } else if (data.startsWith("IMAGE_END")) {
                    receivingImage = false;
                    byte[] imgBytes = imageBuffer.toByteArray();
                    imageCount++;
                    updateStats();
                    displayImage(imgBytes);
                    appendMessage("✅ Image received (" + (imgBytes.length / 1024) + " KB)");
                    addLog("IMAGE", "Image received successfully (" + (imgBytes.length / 1024) + " KB)");
                    
                } else if (receivingImage) {
                    imageBuffer.write(packet.getData(), 0, packet.getLength());
                    addLog("PACKET", "Image chunk received (" + packet.getLength() + " bytes)");
                }
            }
            
        } catch (IOException e) {
            if (isConnected) {
                Platform.runLater(() -> {
                    addLog("ERROR", "Receive error: " + e.getMessage());
                    showError("Receive Error", "Error receiving data: " + e.getMessage());
                });
            }
        }
    }

    private void updateStats() {
        Platform.runLater(() -> 
            statsLabel.setText("Messages: " + messageCount + " | Images: " + imageCount + " | Packets: " + packetsReceived));
    }

    private void updateConnectionStatus(boolean connected) {
        if (connected) {
            connectionStatusLabel.setText("● Connection: Connected");
            connectionStatusLabel.setStyle("-fx-text-fill: " + SUCCESS_GREEN + ";");
        } else {
            connectionStatusLabel.setText("● Connection: Disconnected");
            connectionStatusLabel.setStyle("-fx-text-fill: " + ERROR_RED + ";");
        }
    }

    private void appendMessage(String msg) {
        Platform.runLater(() -> {
            String timestamp = "[" + timeFormat.format(new Date()) + "]";
            messageArea.appendText(timestamp + " " + msg + "\n");
            messageArea.setScrollTop(Double.MAX_VALUE);
        });
    }

    private void addLog(String level, String message) {
        String timestamp = timeFormat.format(new Date());
        String logEntry = String.format("[%s] [%s] %s", timestamp, level, message);
        
        logEntries.add(logEntry);
        
        Platform.runLater(() -> {
            logViewer.appendText(logEntry + "\n");
            logViewer.setScrollTop(Double.MAX_VALUE);
        });
    }

    private void clearLogs() {
        logEntries.clear();
        logViewer.clear();
        addLog("INFO", "Logs cleared by user");
    }

    private void exportLogs() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Export Logs");
        fileChooser.setInitialFileName("wavehub_client_logs_" + 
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

    private void displayImage(byte[] imgBytes) {
        Platform.runLater(() -> {
            try {
                Image img = new Image(new ByteArrayInputStream(imgBytes));
                
                if (!img.isError()) {
                    ImageView imgView = new ImageView(img);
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
                    
                    Label sizeLabel = new Label((imgBytes.length / 1024) + " KB");
                    sizeLabel.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 9));
                    sizeLabel.setStyle("-fx-text-fill: " + TEXT_SECONDARY + ";");
                    sizeLabel.setMaxWidth(100);
                    sizeLabel.setWrapText(true);
                    sizeLabel.setAlignment(Pos.CENTER);
                    
                    card.setOnMouseClicked(e -> showFullImage(img, imgBytes));
                    card.setOnMouseEntered(e -> {
                        card.setStyle("-fx-background-color: " + BG_HOVER + ";" +
                                     "-fx-background-radius: 6;" +
                                     "-fx-border-color: " + ACCENT_BLUE + ";" +
                                     "-fx-border-width: 2;" +
                                     "-fx-border-radius: 6;" +
                                     "-fx-cursor: hand;");
                        card.setScaleX(1.05);
                        card.setScaleY(1.05);
                        showImagePreview(img, card, e.getScreenX(), e.getScreenY());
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
                    
                    card.getChildren().addAll(imgView, sizeLabel);
                    imageGallery.getChildren().add(card);
                } else {
                    addLog("ERROR", "Failed to load received image");
                }
            } catch (Exception e) {
                addLog("ERROR", "Error displaying image: " + e.getMessage());
            }
        });
    }

    private void showFullImage(Image image, byte[] imageData) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Received Image");
        dialog.setHeaderText("Size: " + (imageData.length / 1024) + " KB");
        
        ImageView imgView = new ImageView(image);
        imgView.setPreserveRatio(true);
        
        double maxWidth = 700;
        double maxHeight = 600;
        
        if (image.getWidth() > maxWidth || image.getHeight() > maxHeight) {
            double scale = Math.min(maxWidth / image.getWidth(), maxHeight / image.getHeight());
            imgView.setFitWidth(image.getWidth() * scale);
            imgView.setFitHeight(image.getHeight() * scale);
        }
        
        VBox container = new VBox(10);
        container.setAlignment(Pos.CENTER);
        container.setStyle("-fx-padding: 20; -fx-background-color: " + BG_PRIMARY + ";");
        container.getChildren().add(imgView);
        
        dialog.getDialogPane().setContent(container);
        dialog.getDialogPane().setStyle("-fx-background-color: " + BG_SECONDARY + ";");
        dialog.getDialogPane().getButtonTypes().addAll(
            new ButtonType("Save", ButtonBar.ButtonData.OK_DONE),
            new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE)
        );
        
        dialog.showAndWait().ifPresent(response -> {
            if (response.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                saveImage(imageData);
            }
        });
    }

    private void saveImage(byte[] imageData) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Image");
        fileChooser.setInitialFileName("image_" + System.currentTimeMillis() + ".jpg");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("JPEG", "*.jpg"),
            new FileChooser.ExtensionFilter("PNG", "*.png"),
            new FileChooser.ExtensionFilter("All Files", "*.*")
        );
        
        File file = fileChooser.showSaveDialog(null);
        if (file != null) {
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(imageData);
                showInfo("Success", "Image saved to:\n" + file.getAbsolutePath());
                addLog("INFO", "Image saved to " + file.getAbsolutePath());
            } catch (IOException e) {
                showError("Save Error", "Failed to save image: " + e.getMessage());
                addLog("ERROR", "Save failed: " + e.getMessage());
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
