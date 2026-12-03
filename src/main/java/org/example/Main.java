package org.example;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import javafx.stage.FileChooser;

import org.example.models.User;
import org.example.services.BackendAuthClient;
import org.example.services.RegistrationService;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.List;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class Main extends Application {

    private static final String BACKGROUND = "#0b0b12";
    private static final String SIDEBAR = "#101019";
    private static final String CARD = "#151520";
    private static final String PURPLE = "#9561ff";
    private static final String TEXT = "#f4f2ff";
    private static final String MUTED = "#9290a5";

    private Stage primaryStage;
    private User currentUser;
    private final BackendAuthClient backendAuthClient = new BackendAuthClient();
    private String sessionToken;
    private final RegistrationService registrationService = new RegistrationService();

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        showLoginScreen(null);
        stage.setTitle("StreamForge");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setWidth(1600);
        stage.setHeight(900);
        stage.show();
    }

    // --------------------------- LOGIN SCREEN ---------------------------

    private void showLoginScreen(String message) {
        HBox root = new HBox();
        root.setStyle("-fx-background-color: " + BACKGROUND + ";");

        VBox brandingPanel = createBrandingPanel();
        brandingPanel.setPrefWidth(900);
        brandingPanel.setMinWidth(420);
        HBox.setHgrow(brandingPanel, Priority.SOMETIMES);

        StackPane formPanel = new StackPane();
        formPanel.setStyle("-fx-background-color: #0b0b12;");
        formPanel.setPadding(new Insets(55, 70, 55, 70));
        formPanel.setPrefWidth(700);
        formPanel.setMinWidth(470);
        HBox.setHgrow(formPanel, Priority.ALWAYS);

        VBox form = new VBox(15);
        form.setMaxWidth(440);
        form.setAlignment(Pos.CENTER_LEFT);

        Label feedback = new Label();
        feedback.setWrapText(true);
        feedback.setMaxWidth(Double.MAX_VALUE);
        feedback.setStyle("-fx-text-fill: #ff8585; -fx-font-size: 12px;");
        if (message != null && !message.isBlank()) {
            feedback.setText(message);
            feedback.setStyle("-fx-text-fill: #8ee6bd; -fx-font-size: 12px;");
        }

        TextField emailField = new TextField();
        emailField.setPromptText("Enter your email address");
        styleInput(emailField);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Enter your password");
        styleInput(passwordField);

        CheckBox rememberMe = new CheckBox("Remember me");
        rememberMe.setStyle("-fx-text-fill: " + MUTED + "; -fx-font-size: 12px;");

        Hyperlink forgotPassword = new Hyperlink("Forgot password?");
        forgotPassword.setStyle("-fx-text-fill: #aa86ff; -fx-font-size: 11px; -fx-border-color: transparent;");
        forgotPassword.setOnAction(e -> {
            feedback.setStyle("-fx-text-fill: #c5b4ee; -fx-font-size: 12px;");
            feedback.setText("Password recovery will be added in a later step.");
        });

        HBox options = new HBox();
        options.setAlignment(Pos.CENTER_LEFT);
        Region optionsSpacer = new Region();
        HBox.setHgrow(optionsSpacer, Priority.ALWAYS);
        options.getChildren().addAll(rememberMe, optionsSpacer, forgotPassword);

        Button signInButton = primaryButton("Sign in   →");
        signInButton.setOnAction(e -> {
            feedback.setText("");

            if (emailField.getText().isBlank() || passwordField.getText().isBlank()) {
                feedback.setStyle("-fx-text-fill: #ff8585; -fx-font-size: 12px;");
                feedback.setText("Please enter your email address and password.");
                return;
            }

            signInButton.setDisable(true);
            signInButton.setText("Signing in...");

            BackendAuthClient.LoginResult result = backendAuthClient.login(
                    emailField.getText().trim(),
                    passwordField.getText()
            );

            signInButton.setDisable(false);
            signInButton.setText("Sign in   →");

            if (result.successful()) {
                sessionToken = result.sessionToken();

                User user = new User(
                        result.userId(),
                        result.username(),
                        result.email(),
                        ""
                );

                showDashboard(user);
            } else {
                feedback.setStyle("-fx-text-fill: #ff8585; -fx-font-size: 12px;");
                feedback.setText(result.message());
            }
        });

        HBox divider = createDivider("New to StreamForge?");
        Button createAccountButton = secondaryButton("Create an account");
        createAccountButton.setOnAction(e -> showRegistrationScreen());

        form.getChildren().addAll(
                authEyebrow("WELCOME TO STREAMFORGE"),
                authTitle("Sign in to your account"),
                authSubtitle("Your next best stream starts with better decisions."),
                spacer(24),
                fieldLabel("Email address"), emailField,
                fieldLabel("Password"), passwordField,
                options, feedback, signInButton,
                spacer(10), divider, createAccountButton,
                legalLabel()
        );

        formPanel.getChildren().add(form);
        StackPane.setAlignment(form, Pos.CENTER);
        root.getChildren().addAll(brandingPanel, formPanel);

        primaryStage.setScene(new Scene(root, 1600, 900));
        primaryStage.setTitle("StreamForge | Sign In");
    }

    // ------------------------ REGISTRATION SCREEN -----------------------

    private void showRegistrationScreen() {
        HBox root = new HBox();
        root.setStyle("-fx-background-color: " + BACKGROUND + ";");

        VBox brandingPanel = createBrandingPanel();
        brandingPanel.setPrefWidth(900);
        brandingPanel.setMinWidth(420);
        HBox.setHgrow(brandingPanel, Priority.SOMETIMES);

        StackPane formPanel = new StackPane();
        formPanel.setStyle("-fx-background-color: #0b0b12;");
        formPanel.setPadding(new Insets(35, 70, 35, 70));
        formPanel.setPrefWidth(700);
        formPanel.setMinWidth(470);
        HBox.setHgrow(formPanel, Priority.ALWAYS);

        VBox form = new VBox(11);
        form.setMaxWidth(440);
        form.setAlignment(Pos.CENTER_LEFT);

        TextField usernameField = new TextField();
        usernameField.setPromptText("Choose a username");
        styleInput(usernameField);

        TextField emailField = new TextField();
        emailField.setPromptText("Enter your email address");
        styleInput(emailField);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Create a password (at least 8 characters)");
        styleInput(passwordField);

        PasswordField confirmField = new PasswordField();
        confirmField.setPromptText("Confirm your password");
        styleInput(confirmField);

        Label feedback = new Label();
        feedback.setWrapText(true);
        feedback.setMaxWidth(Double.MAX_VALUE);
        feedback.setStyle("-fx-text-fill: #ff8585; -fx-font-size: 12px;");

        Button createButton = primaryButton("Create account   →");
        createButton.setOnAction(e -> {
            feedback.setText("");
            String password = passwordField.getText();

            if (!password.equals(confirmField.getText())) {
                feedback.setText("Your passwords do not match.");
                return;
            }

            try {
                registrationService.registerUser(
                        usernameField.getText(), emailField.getText(), password);
                showLoginScreen("Your account was created. You can now sign in.");
            } catch (IllegalArgumentException ex) {
                feedback.setText(ex.getMessage());
            } catch (SQLException ex) {
                String error = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
                if (error.contains("duplicate") || error.contains("unique")) {
                    feedback.setText("That username or email is already registered.");
                } else {
                    feedback.setText("Could not create your account. Check your database connection.");
                    ex.printStackTrace();
                }
            }
        });

        Button backToLogin = secondaryButton("Back to sign in");
        backToLogin.setOnAction(e -> showLoginScreen(null));

        form.getChildren().addAll(
                authEyebrow("JOIN STREAMFORGE"),
                authTitle("Create your account"),
                authSubtitle("Build a clearer picture of your creator journey."),
                spacer(10),
                fieldLabel("Username"), usernameField,
                fieldLabel("Email address"), emailField,
                fieldLabel("Password"), passwordField,
                fieldLabel("Confirm password"), confirmField,
                feedback, createButton,
                spacer(5), createDivider("Already have an account?"),
                backToLogin
        );

        formPanel.getChildren().add(form);
        StackPane.setAlignment(form, Pos.CENTER);
        root.getChildren().addAll(brandingPanel, formPanel);

        primaryStage.setScene(new Scene(root, 1600, 900));
        primaryStage.setTitle("StreamForge | Create Account");
    }

    // ----------------------------- BRANDING -----------------------------

    private VBox createBrandingPanel() {
        VBox panel = new VBox();
        panel.setPadding(new Insets(32, 60, 38, 60));
        panel.setStyle(
                "-fx-background-color: linear-gradient(to bottom right, #171225, #100e19 65%, #17102a);" +
                        "-fx-border-color: transparent #282235 transparent transparent;"
        );

        HBox logoRow = new HBox(12);
        logoRow.setAlignment(Pos.CENTER_LEFT);

        StackPane logoIcon = new StackPane();
        logoIcon.setMinSize(38, 38);
        logoIcon.setMaxSize(38, 38);
        logoIcon.setStyle("-fx-background-color: linear-gradient(to bottom right, #a16aff, #6938d4); -fx-background-radius: 11;");
        Label bolt = new Label("ϟ");
        bolt.setFont(Font.font("Arial", FontWeight.BOLD, 25));
        bolt.setTextFill(Color.WHITE);
        logoIcon.getChildren().add(bolt);

        Label logoText = new Label("StreamForge");
        logoText.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        logoText.setTextFill(Color.web("#f4f0ff"));
        logoRow.getChildren().addAll(logoIcon, logoText);

        VBox messageBlock = new VBox(17);
        messageBlock.setMaxWidth(620);
        messageBlock.setAlignment(Pos.CENTER_LEFT);

        Label pill = new Label("✧  Smarter streaming starts here");
        pill.setPadding(new Insets(7, 13, 7, 13));
        pill.setStyle("-fx-background-color: #2a1d43; -fx-background-radius: 20; -fx-text-fill: #c4a9ff; -fx-font-size: 11px; -fx-font-weight: bold;");

        Label headline = new Label("Know what works.\nKnow what to do next.");
        headline.setWrapText(true);
        headline.setFont(Font.font("Arial", FontWeight.NORMAL, 43));
        headline.setTextFill(Color.web("#f6f2ff"));

        Label description = new Label(
                "Turn your stream history into clear, useful decisions—without becoming an analytics expert.");
        description.setWrapText(true);
        description.setMaxWidth(560);
        description.setFont(Font.font("Arial", 16));
        description.setTextFill(Color.web("#a69bbd"));

        HBox insightCard = new HBox(15);
        insightCard.setAlignment(Pos.CENTER_LEFT);
        insightCard.setPadding(new Insets(18));
        insightCard.setMaxWidth(500);
        insightCard.setStyle("-fx-background-color: #191527; -fx-border-color: #3a2a59; -fx-border-radius: 14; -fx-background-radius: 14;");

        StackPane insightIcon = new StackPane();
        insightIcon.setMinSize(42, 42);
        insightIcon.setMaxSize(42, 42);
        insightIcon.setStyle("-fx-background-color: #12332f; -fx-background-radius: 11;");
        Label trend = new Label("↗");
        trend.setFont(Font.font("Arial", FontWeight.BOLD, 24));
        trend.setTextFill(Color.web("#36d6a0"));
        insightIcon.getChildren().add(trend);

        VBox insightText = new VBox(6);
        Label insightEyebrow = new Label("CONTENT INSIGHT");
        insightEyebrow.setStyle("-fx-text-fill: #777187; -fx-font-size: 10px;");
        Label insightTitle = new Label("Your content performance, made clearer.");
        insightTitle.setStyle("-fx-text-fill: #eeeaf8; -fx-font-size: 13px; -fx-font-weight: bold;");
        insightText.getChildren().addAll(insightEyebrow, insightTitle);
        insightCard.getChildren().addAll(insightIcon, insightText);

        messageBlock.getChildren().addAll(pill, headline, description, spacer(18), insightCard);

        Region topSpacer = new Region();
        Region bottomSpacer = new Region();
        VBox.setVgrow(topSpacer, Priority.ALWAYS);
        VBox.setVgrow(bottomSpacer, Priority.ALWAYS);
        panel.getChildren().addAll(logoRow, topSpacer, messageBlock, bottomSpacer);
        return panel;
    }

    // -------------------------- SHARED UI HELPERS -----------------------

    private Label authEyebrow(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #a88af5; -fx-font-size: 11px; -fx-font-weight: bold; -fx-letter-spacing: 1.2px;");
        return label;
    }

    private Label authTitle(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setFont(Font.font("Arial", FontWeight.NORMAL, 29));
        label.setTextFill(Color.web(TEXT));
        return label;
    }

    private Label authSubtitle(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: #9995a8; -fx-font-size: 13px;");
        return label;
    }

    private Label fieldLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #ddd9e9; -fx-font-size: 12px; -fx-font-weight: bold;");
        return label;
    }

    private Label legalLabel() {
        Label label = new Label("By continuing, you agree to our Terms and Privacy Policy.");
        label.setStyle("-fx-text-fill: #656274; -fx-font-size: 10px;");
        label.setWrapText(true);
        return label;
    }

    private void styleInput(TextField field) {
        field.setPrefHeight(48);
        field.setMaxWidth(Double.MAX_VALUE);
        field.setStyle(
                "-fx-background-color: #191923;" +
                        "-fx-control-inner-background: #191923;" +
                        "-fx-text-fill: #f4f2ff;" +
                        "-fx-prompt-text-fill: #777487;" +
                        "-fx-border-color: #302d3c;" +
                        "-fx-border-radius: 9; -fx-background-radius: 9;" +
                        "-fx-padding: 0 14; -fx-font-size: 13px;"
        );
    }

    private Button primaryButton(String text) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setPrefHeight(50);
        button.setStyle(
                "-fx-background-color: linear-gradient(to right, #8955ed, #7040dc);" +
                        "-fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold;" +
                        "-fx-background-radius: 9; -fx-cursor: hand;"
        );
        return button;
    }

    private Button secondaryButton(String text) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setPrefHeight(48);
        button.setStyle(
                "-fx-background-color: #1a1924; -fx-text-fill: #d5c8f5;" +
                        "-fx-border-color: #353142; -fx-border-radius: 9;" +
                        "-fx-background-radius: 9; -fx-font-size: 13px; -fx-cursor: hand;"
        );
        return button;
    }

    private HBox createDivider(String text) {
        HBox divider = new HBox(12);
        divider.setAlignment(Pos.CENTER);
        Region line1 = dividerLine();
        Region line2 = dividerLine();
        HBox.setHgrow(line1, Priority.ALWAYS);
        HBox.setHgrow(line2, Priority.ALWAYS);
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #777487; -fx-font-size: 11px;");
        divider.getChildren().addAll(line1, label, line2);
        return divider;
    }

    private HBox createDividerUnused(String text) {
        return createDivider(text);
    }

    private Region dividerLine() {
        Region line = new Region();
        line.setPrefHeight(1);
        line.setStyle("-fx-background-color: #302d3a;");
        return line;
    }

    private Region spacer(double height) {
        Region region = new Region();
        region.setMinHeight(height);
        region.setPrefHeight(height);
        return region;
    }

    // ------------------------ EXISTING DASHBOARD ------------------------

    private void showDashboard(User user) {
        this.currentUser = user;
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: " + BACKGROUND + ";");
        root.setLeft(createSidebar(user, "Dashboard"));

        VBox content = new VBox(22);
        content.setPadding(new Insets(30));

        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);

        VBox welcome = new VBox(5);
        Label heading = new Label("Welcome to StreamForge, " + user.getUsername());
        heading.setFont(Font.font("Arial", FontWeight.BOLD, 25));
        heading.setTextFill(Color.web(TEXT));

        Label subtitle = new Label("Your creator performance at a glance.");
        subtitle.setTextFill(Color.web(MUTED));
        welcome.getChildren().addAll(heading, subtitle);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        Button notifications = new Button("♧");
        notifications.setStyle(
                "-fx-background-color: " + CARD + ";" +
                        "-fx-text-fill: white; -fx-font-size: 18px;" +
                        "-fx-background-radius: 10; -fx-padding: 10 16;"
        );
        header.getChildren().addAll(welcome, headerSpacer, notifications);

        HBox banner = new HBox(12);
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.setPadding(new Insets(17));
        banner.setStyle(
                "-fx-background-color: #191426;" +
                        "-fx-border-color: #39265c; -fx-border-radius: 12;" +
                        "-fx-background-radius: 12;"
        );

        Label bannerIcon = new Label("✧");
        bannerIcon.setTextFill(Color.web(PURPLE));
        bannerIcon.setFont(Font.font(22));

        VBox bannerText = new VBox(4);
        Label bannerTitle = new Label("Your creator journey starts here.");
        bannerTitle.setTextFill(Color.web(TEXT));
        bannerTitle.setFont(Font.font("Arial", FontWeight.BOLD, 13));

        Label bannerSubtitle = new Label(
                "Connect your platforms to start analyzing your performance."
        );
        bannerSubtitle.setTextFill(Color.web(MUTED));
        bannerText.getChildren().addAll(bannerTitle, bannerSubtitle);
        banner.getChildren().addAll(bannerIcon, bannerText);

        // REAL TWITCH LIVE STATUS PANEL
        VBox livePanel = new VBox(10);
        livePanel.setPadding(new Insets(18));
        livePanel.setStyle(
                "-fx-background-color: " + CARD + ";" +
                        "-fx-background-radius: 14; -fx-border-color: #272735;" +
                        "-fx-border-radius: 14;"
        );
        Label liveHeading = new Label("TWITCH LIVE STATUS");
        liveHeading.setTextFill(Color.web(PURPLE));
        liveHeading.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        Label liveStatusLabel = new Label("Checking Twitch live status...");
        liveStatusLabel.setTextFill(Color.web(TEXT));
        liveStatusLabel.setFont(Font.font("Arial", FontWeight.BOLD, 18));
        Label liveStreamTitle = new Label("");
        liveStreamTitle.setTextFill(Color.web(TEXT));
        liveStreamTitle.setWrapText(true);
        Label liveGame = new Label("");
        liveGame.setTextFill(Color.web(MUTED));
        Label liveViewers = new Label("");
        liveViewers.setTextFill(Color.web(MUTED));
        livePanel.getChildren().addAll(liveHeading, liveStatusLabel, liveStreamTitle, liveGame, liveViewers);
        loadTwitchLiveStatus(liveStatusLabel, liveStreamTitle, liveGame, liveViewers);

        HBox metrics = new HBox(14);
        metrics.getChildren().addAll(
                metricCard("Average Viewers", "Loading...", "Tracked streams"),
                metricCard("Current Followers", "Loading...", "Latest Twitch snapshot"),
                metricCard("VOD Views", "Loading...", "Imported Twitch broadcasts"),
                metricCard("Tracked Streams", "Loading...", "Streams monitored by StreamForge")
        );
        loadDashboardMetrics(metrics);

        VBox chartContainer = new VBox(16);
        chartContainer.setPadding(new Insets(22));
        chartContainer.setStyle(
                "-fx-background-color: " + CARD + ";" +
                        "-fx-background-radius: 16; -fx-border-color: #292938;" +
                        "-fx-border-radius: 16;"
        );

        HBox chartHeader = new HBox(12);
        chartHeader.setAlignment(Pos.CENTER_LEFT);
        VBox chartHeadingBox = new VBox(5);
        Label chartHeading = new Label("AUDIENCE PERFORMANCE");
        chartHeading.setTextFill(Color.web(PURPLE));
        chartHeading.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        Label chartTitle = new Label("Your viewer trend");
        chartTitle.setTextFill(Color.web(TEXT));
        chartTitle.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        Label chartSubtitle = new Label("See how your audience changes as each stream progresses. Hover over a point for details.");
        chartSubtitle.setTextFill(Color.web(MUTED));
        chartSubtitle.setFont(Font.font(11));
        chartHeadingBox.getChildren().addAll(chartHeading, chartTitle, chartSubtitle);
        Region chartHeaderSpacer = new Region();
        HBox.setHgrow(chartHeaderSpacer, Priority.ALWAYS);
        Label chartSource = new Label("LIVE DATA HISTORY");
        chartSource.setStyle("-fx-background-color: #211a32; -fx-text-fill: #b99aff; -fx-background-radius: 20; -fx-padding: 7 11; -fx-font-size: 10px; -fx-font-weight: bold;");
        ComboBox<String> streamChartSelector = new ComboBox<>();
        streamChartSelector.setPromptText("All streams");
        streamChartSelector.setValue("All streams");
        streamChartSelector.setMinWidth(220);
        streamChartSelector.setStyle("-fx-background-color: #20202d; -fx-text-fill: " + TEXT + "; -fx-font-size: 11px;");
        chartHeader.getChildren().addAll(chartHeadingBox, chartHeaderSpacer, streamChartSelector, chartSource);

        HBox audienceStats = new HBox(12);
        audienceStats.getChildren().addAll(
                metricCard("Latest Viewers", "Loading...", "Most recent recorded reading"),
                metricCard("Peak Recorded", "Loading...", "Highest sampled audience"),
                metricCard("Average Reading", "Loading...", "Across saved viewer samples"),
                metricCard("Data Points", "Loading...", "Recorded viewer snapshots")
        );
        audienceStats.setFillHeight(true);

        NumberAxis dashboardTimeAxis = new NumberAxis();
        NumberAxis dashboardViewerAxis = new NumberAxis();
        dashboardTimeAxis.setLabel("Minutes since stream started");
        dashboardViewerAxis.setLabel("Concurrent viewers");
        dashboardTimeAxis.setTickLabelFill(Color.web(MUTED));
        dashboardViewerAxis.setTickLabelFill(Color.web(MUTED));
        dashboardViewerAxis.setForceZeroInRange(true);
        LineChart<Number, Number> dashboardChart = new LineChart<>(dashboardTimeAxis, dashboardViewerAxis);
        dashboardChart.setTitle("");
        dashboardChart.setLegendVisible(true);
        dashboardChart.setAnimated(false);
        dashboardChart.setCreateSymbols(true);
        dashboardChart.setAlternativeRowFillVisible(false);
        dashboardChart.setPrefHeight(390);
        dashboardChart.setMinHeight(350);
        dashboardChart.setStyle("-fx-background-color: transparent;");

        VBox streamBreakdown = new VBox(9);
        Label breakdownTitle = new Label("STREAM-BY-STREAM BREAKDOWN");
        breakdownTitle.setTextFill(Color.web(PURPLE));
        breakdownTitle.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        Label breakdownHint = new Label("Compare the recorded audience for each stream below the chart.");
        breakdownHint.setTextFill(Color.web(MUTED));
        breakdownHint.setFont(Font.font(11));
        streamBreakdown.getChildren().addAll(breakdownTitle, breakdownHint);

        Label chartStatus = new Label("Loading your actual Twitch viewer history...");
        chartStatus.setTextFill(Color.web(MUTED));
        chartStatus.setFont(Font.font(11));
        chartContainer.getChildren().addAll(chartHeader, audienceStats, dashboardChart, streamBreakdown, chartStatus);
        loadDashboardViewerChart(audienceStats, dashboardChart, streamBreakdown, chartStatus, streamChartSelector);

        VBox activity = new VBox(10);
        activity.setPadding(new Insets(18));
        activity.setStyle(
                "-fx-background-color: " + CARD + ";" +
                        "-fx-background-radius: 14;"
        );

        Label activityHeading = new Label("CONTENT PERFORMANCE");
        activityHeading.setTextFill(Color.web(PURPLE));
        activityHeading.setFont(Font.font("Arial", FontWeight.BOLD, 11));

        Label activitySubtitle = new Label("Recent activity");
        activitySubtitle.setTextFill(Color.web(TEXT));
        activitySubtitle.setFont(Font.font("Arial", FontWeight.BOLD, 17));

        Label emptyActivity = new Label(
                "Your recent streams and content will appear here after you connect a platform."
        );
        emptyActivity.setTextFill(Color.web(MUTED));
        activity.getChildren().addAll(activityHeading, activitySubtitle, emptyActivity);

        content.getChildren().addAll(header, banner, livePanel, metrics, chartContainer, activity);
        root.setCenter(wrapInScrollPane(content));

        primaryStage.setScene(new Scene(root, 1440, 900));
        primaryStage.setTitle("StreamForge | Creator Dashboard");
    }

    private void loadDashboardViewerChart(HBox stats, LineChart<Number, Number> chart,
                                          VBox streamBreakdown, Label status,
                                          ComboBox<String> streamSelector) {
        if (sessionToken == null || sessionToken.isBlank()) {
            stats.getChildren().setAll(
                    metricCard("Latest Viewers", "—", "Sign in to load viewer history"),
                    metricCard("Peak Recorded", "—", "Sign in to load viewer history"),
                    metricCard("Average Reading", "—", "Sign in to load viewer history"),
                    metricCard("Data Points", "—", "Sign in to load viewer history")
            );
            streamBreakdown.getChildren().setAll(new Label("Sign in to see your stream-by-stream breakdown."));
            status.setText("Sign in and connect Twitch to see your recorded audience trend.");
            return;
        }

        status.setText("Loading every tracked stream with saved viewer readings...");
        Thread worker = new Thread(() -> {
            BackendAuthClient.StreamHistoryResult history = backendAuthClient.getStreamHistory(sessionToken);
            BackendAuthClient.ViewerSnapshotResult snapshotResult = backendAuthClient.getViewerSnapshots(sessionToken);
            Platform.runLater(() -> {
                chart.getData().clear();
                streamBreakdown.getChildren().removeIf(node -> node != streamBreakdown.getChildren().get(0)
                        && node != streamBreakdown.getChildren().get(1));

                if (history == null || !history.successful()) {
                    status.setText(history == null ? "Stream history could not be loaded." : history.message());
                    return;
                }
                if (snapshotResult == null || !snapshotResult.successful()) {
                    status.setText(snapshotResult == null ? "Viewer history could not be loaded." : snapshotResult.message());
                    return;
                }

                // Stream history is metadata only. Viewer snapshots are the source of truth
                // for which streams have recorded audience data. Do not require the history
                // record's viewerSamples count to be populated before showing real snapshots.
                java.util.Map<String, BackendAuthClient.StreamHistoryRecord> streamDetails =
                        history.records().stream()
                                .filter(r -> r.twitchStreamId() != null && !r.twitchStreamId().isBlank())
                                .collect(java.util.stream.Collectors.toMap(
                                        BackendAuthClient.StreamHistoryRecord::twitchStreamId,
                                        r -> r,
                                        (first, later) -> later,
                                        java.util.LinkedHashMap::new));

                List<BackendAuthClient.ViewerSnapshotRecord> readings = snapshotResult.snapshots().stream()
                        .filter(r -> r.twitchStreamId() != null && !r.twitchStreamId().isBlank())
                        .filter(r -> r.capturedAt() != null && !r.capturedAt().isBlank())
                        .sorted(java.util.Comparator.comparing(BackendAuthClient.ViewerSnapshotRecord::capturedAt))
                        .toList();

                if (readings.isEmpty()) {
                    stats.getChildren().setAll(
                            metricCard("Latest Viewers", "—", "No readings recorded yet"),
                            metricCard("Peak Recorded", "—", "No readings recorded yet"),
                            metricCard("Average Reading", "—", "No readings recorded yet"),
                            metricCard("Data Points", "0", "No viewer snapshots saved")
                    );
                    status.setText("No viewer readings yet. Keep StreamForge running during your next live stream to build this chart.");
                    streamBreakdown.getChildren().add(new Label("No tracked streams have viewer readings yet."));
                    return;
                }

                BackendAuthClient.ViewerSnapshotRecord latest = readings.get(readings.size() - 1);
                int peak = readings.stream().mapToInt(BackendAuthClient.ViewerSnapshotRecord::viewerCount).max().orElse(0);
                double average = readings.stream().mapToInt(BackendAuthClient.ViewerSnapshotRecord::viewerCount).average().orElse(0);
                stats.getChildren().setAll(
                        metricCard("Latest Viewers", String.valueOf(latest.viewerCount()), "Most recent recorded reading"),
                        metricCard("Peak Recorded", String.valueOf(peak), "Highest sampled audience"),
                        metricCard("Average Reading", String.format(Locale.US, "%.1f", average), "Across saved viewer samples"),
                        metricCard("Data Points", String.format(Locale.US, "%,d", readings.size()), "Recorded viewer snapshots")
                );

                // Compare streams by elapsed time, so the chart reads like a normal audience timeline.
                // Each stream starts at minute zero and keeps its own clearly named series.
                java.util.Map<String, List<BackendAuthClient.ViewerSnapshotRecord>> byStream = readings.stream()
                        .collect(java.util.stream.Collectors.groupingBy(
                                BackendAuthClient.ViewerSnapshotRecord::twitchStreamId,
                                java.util.TreeMap::new, java.util.stream.Collectors.toList()));

                List<java.util.Map.Entry<String, List<BackendAuthClient.ViewerSnapshotRecord>>> orderedStreams =
                        byStream.entrySet().stream()
                                .sorted((a, b) -> b.getValue().get(b.getValue().size() - 1).capturedAt()
                                        .compareTo(a.getValue().get(a.getValue().size() - 1).capturedAt()))
                                .toList();

                int maximumViewers = 0;
                double maximumMinutes = 0;
                java.util.Map<String, XYChart.Series<Number, Number>> seriesByStream = new java.util.LinkedHashMap<>();
                java.util.Map<String, List<BackendAuthClient.ViewerSnapshotRecord>> readingsByStream = new java.util.LinkedHashMap<>();
                for (var entry : orderedStreams) {
                    String streamId = entry.getKey();
                    List<BackendAuthClient.ViewerSnapshotRecord> streamReadings = entry.getValue();
                    BackendAuthClient.StreamHistoryRecord details = streamDetails.get(streamId);
                    BackendAuthClient.ViewerSnapshotRecord first = streamReadings.get(0);

                    String streamTitle = safeText(details == null ? null : details.streamTitle(),
                            safeText(first.streamTitle(), "Untitled stream"));
                    String gameName = safeText(details == null ? null : details.gameName(),
                            safeText(first.gameName(), "Unknown game"));

                    String streamDate;
                    Instant streamStart;
                    try {
                        String startValue = details == null ? null : details.startedAt();
                        streamStart = (startValue == null || startValue.isBlank())
                                ? Instant.parse(first.capturedAt())
                                : Instant.parse(startValue);
                        streamDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
                                .withZone(ZoneId.of("America/New_York"))
                                .format(streamStart);
                    } catch (Exception ignored) {
                        streamStart = Instant.parse(first.capturedAt());
                        streamDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
                                .withZone(ZoneId.of("America/New_York"))
                                .format(streamStart);
                    }

                    XYChart.Series<Number, Number> series = new XYChart.Series<>();
                    series.setName(streamTitle + " — " + gameName + " — " + streamDate);
                    readingsByStream.put(series.getName(), streamReadings);
                    int streamPeak = streamReadings.stream()
                            .mapToInt(BackendAuthClient.ViewerSnapshotRecord::viewerCount).max().orElse(0);
                    double streamAverage = streamReadings.stream()
                            .mapToInt(BackendAuthClient.ViewerSnapshotRecord::viewerCount).average().orElse(0);
                    int streamLatest = streamReadings.get(streamReadings.size() - 1).viewerCount();

                    HBox breakdownRow = new HBox(14);
                    breakdownRow.setAlignment(Pos.CENTER_LEFT);
                    breakdownRow.setPadding(new Insets(12, 14, 12, 14));
                    breakdownRow.setStyle("-fx-background-color: #10101a; -fx-background-radius: 10; -fx-border-color: #292938; -fx-border-radius: 10;");
                    VBox streamIdentity = new VBox(4);
                    Label streamNameLabel = new Label(streamTitle);
                    streamNameLabel.setTextFill(Color.web(TEXT));
                    streamNameLabel.setFont(Font.font("Arial", FontWeight.BOLD, 12));
                    streamNameLabel.setWrapText(true);
                    Label streamMetaLabel = new Label(gameName + "  ·  " + streamDate);
                    streamMetaLabel.setTextFill(Color.web(MUTED));
                    streamMetaLabel.setFont(Font.font(10));
                    streamIdentity.getChildren().addAll(streamNameLabel, streamMetaLabel);
                    HBox.setHgrow(streamIdentity, Priority.ALWAYS);
                    VBox sampleMetric = chartBreakdownMetric("READINGS", String.valueOf(streamReadings.size()));
                    VBox peakMetric = chartBreakdownMetric("PEAK VIEWERS", String.valueOf(streamPeak));
                    VBox averageMetric = chartBreakdownMetric("AVG VIEWERS", String.format(Locale.US, "%.1f", streamAverage));
                    VBox latestMetric = chartBreakdownMetric("LATEST", String.valueOf(streamLatest));
                    breakdownRow.getChildren().addAll(streamIdentity, sampleMetric, peakMetric, averageMetric, latestMetric);
                    streamBreakdown.getChildren().add(breakdownRow);

                    for (BackendAuthClient.ViewerSnapshotRecord reading : streamReadings) {
                        Instant captured;
                        try {
                            captured = Instant.parse(reading.capturedAt());
                        } catch (Exception ignored) {
                            continue;
                        }

                        double elapsedMinutes = Math.max(0,
                                java.time.Duration.between(streamStart, captured).toMillis() / 60000.0);
                        maximumMinutes = Math.max(maximumMinutes, elapsedMinutes);
                        maximumViewers = Math.max(maximumViewers, reading.viewerCount());

                        String fullTime = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm:ss a", Locale.US)
                                .withZone(ZoneId.of("America/New_York"))
                                .format(captured) + " ET";
                        String tip = "Stream: " + streamTitle
                                + "\\nGame: " + gameName
                                + "\\nDate/time: " + fullTime
                                + "\\nTime into stream: " + String.format(Locale.US, "%.1f minutes", elapsedMinutes)
                                + "\\nViewers: " + reading.viewerCount();

                        XYChart.Data<Number, Number> point =
                                new XYChart.Data<>(elapsedMinutes, reading.viewerCount());
                        point.nodeProperty().addListener((obs, oldNode, node) -> {
                            if (node != null) {
                                Tooltip tooltip = new Tooltip(tip);
                                tooltip.setShowDelay(javafx.util.Duration.millis(150));
                                Tooltip.install(node, tooltip);
                            }
                        });
                        series.getData().add(point);
                    }

                    if (!series.getData().isEmpty()) {
                        seriesByStream.put(series.getName(), series);
                    }
                }

                // Keep every tracked stream available, while letting the user focus on one stream.
                streamSelector.getItems().setAll("All streams");
                streamSelector.getItems().addAll(seriesByStream.keySet());
                streamSelector.setValue("All streams");
                chart.getData().setAll(seriesByStream.values());
                streamSelector.setOnAction(event -> {
                    String selected = streamSelector.getValue();
                    if (selected == null || "All streams".equals(selected)) {
                        chart.getData().setAll(seriesByStream.values());
                        stats.getChildren().setAll(
                                metricCard("Latest Viewers", String.valueOf(latest.viewerCount()), "Most recent recorded reading"),
                                metricCard("Peak Recorded", String.valueOf(peak), "Highest sampled audience"),
                                metricCard("Average Reading", String.format(Locale.US, "%.1f", average), "Across saved viewer samples"),
                                metricCard("Data Points", String.format(Locale.US, "%,d", readings.size()), "Recorded viewer snapshots")
                        );
                        status.setText("Showing all " + seriesByStream.size() + " tracked streams. Select a stream to focus on its viewer trend.");
                    } else {
                        XYChart.Series<Number, Number> selectedSeries = seriesByStream.get(selected);
                        if (selectedSeries != null) {
                            chart.getData().setAll(selectedSeries);
                            List<BackendAuthClient.ViewerSnapshotRecord> selectedReadings = readingsByStream.get(selected);
                            int selectedPeak = selectedReadings.stream().mapToInt(BackendAuthClient.ViewerSnapshotRecord::viewerCount).max().orElse(0);
                            double selectedAverage = selectedReadings.stream().mapToInt(BackendAuthClient.ViewerSnapshotRecord::viewerCount).average().orElse(0);
                            int selectedLatest = selectedReadings.get(selectedReadings.size() - 1).viewerCount();
                            stats.getChildren().setAll(
                                    metricCard("Latest Viewers", String.valueOf(selectedLatest), "Selected stream"),
                                    metricCard("Peak Recorded", String.valueOf(selectedPeak), "Selected stream"),
                                    metricCard("Average Reading", String.format(Locale.US, "%.1f", selectedAverage), "Selected stream"),
                                    metricCard("Data Points", String.valueOf(selectedReadings.size()), "Selected stream samples")
                            );
                            status.setText("Showing " + selected + ". Hover over a point for its exact capture time and viewer count.");
                        }
                    }
                });

                NumberAxis timeAxis = (NumberAxis) chart.getXAxis();
                NumberAxis viewerAxis = (NumberAxis) chart.getYAxis();
                timeAxis.setLowerBound(0);
                timeAxis.setUpperBound(Math.max(2, Math.ceil(maximumMinutes + 1)));
                timeAxis.setTickUnit(Math.max(1, Math.ceil(timeAxis.getUpperBound() / 10.0)));
                timeAxis.setTickLabelFormatter(new javafx.util.converter.NumberStringConverter("0"));
                timeAxis.setAutoRanging(false);

                viewerAxis.setLowerBound(0);
                double viewerUpperBound = Math.max(4, Math.ceil(maximumViewers * 1.5));
                viewerAxis.setUpperBound(viewerUpperBound);
                viewerAxis.setTickUnit(Math.max(1, Math.ceil(viewerUpperBound / 8.0)));
                viewerAxis.setTickLabelFormatter(new javafx.util.converter.NumberStringConverter("0"));
                viewerAxis.setAutoRanging(false);

                String latestTime;
                try {
                    latestTime = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.US)
                            .withZone(ZoneId.of("America/New_York"))
                            .format(Instant.parse(latest.capturedAt())) + " ET";
                } catch (Exception ignored) {
                    latestTime = latest.capturedAt();
                }
                status.setText("Showing all " + seriesByStream.size() + " tracked streams. Use the dropdown to focus on one stream. Latest sample: "
                        + latestTime + ". Hover over a point for its exact capture time and viewer count.");
            });
        }, "dashboard-viewer-chart-loader");
        worker.setDaemon(true);
        worker.start();
    }


    private VBox chartBreakdownMetric(String heading, String value) {
        VBox metric = new VBox(3);
        metric.setAlignment(Pos.CENTER_RIGHT);
        Label headingLabel = new Label(heading);
        headingLabel.setTextFill(Color.web(MUTED));
        headingLabel.setFont(Font.font("Arial", FontWeight.BOLD, 9));
        Label valueLabel = new Label(value);
        valueLabel.setTextFill(Color.web(TEXT));
        valueLabel.setFont(Font.font("Arial", FontWeight.BOLD, 13));
        metric.getChildren().addAll(headingLabel, valueLabel);
        metric.setMinWidth(66);
        return metric;
    }

    private void loadDashboardMetrics(HBox metrics) {
        if (sessionToken == null || sessionToken.isBlank()) {
            metrics.getChildren().setAll(
                    metricCard("Average Viewers", "—", "Sign in to load analytics"),
                    metricCard("Current Followers", "—", "Sign in to load analytics"),
                    metricCard("VOD Views", "—", "Sign in to load analytics"),
                    metricCard("Tracked Streams", "—", "Sign in to load analytics")
            );
            return;
        }

        Thread worker = new Thread(() -> {
            BackendAuthClient.StreamHistoryResult streams = backendAuthClient.getStreamHistory(sessionToken);
            BackendAuthClient.FollowerSnapshotResult followers = backendAuthClient.getFollowerSnapshots(sessionToken);

            Platform.runLater(() -> {
                List<BackendAuthClient.StreamHistoryRecord> tracked =
                        streams != null && streams.successful()
                                ? streams.records().stream()
                                    .filter(r -> "tracked".equalsIgnoreCase(r.streamSource()) && r.viewerSamples() > 0)
                                    .toList()
                                : List.of();

                String averageViewers = tracked.isEmpty() ? "—" : String.format(Locale.US, "%.1f",
                        tracked.stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                                .average().orElse(0));
                String trackedCount = streams == null || !streams.successful()
                        ? "Unavailable" : String.valueOf(tracked.size());

                String followerCount = "—";
                if (followers != null && followers.successful() && !followers.snapshots().isEmpty()) {
                    BackendAuthClient.FollowerSnapshotRecord latest = followers.snapshots().stream()
                            .filter(snapshot -> snapshot.capturedAt() != null && !snapshot.capturedAt().isBlank())
                            .max(java.util.Comparator.comparing(BackendAuthClient.FollowerSnapshotRecord::capturedAt))
                            .orElse(null);
                    if (latest != null) followerCount = String.format(Locale.US, "%,d", latest.followerCount());
                }

                long vodViews = streams == null || !streams.successful() ? -1
                        : streams.records().stream()
                            .filter(r -> r.videoViews() != null)
                            .mapToLong(r -> Math.max(0, r.videoViews()))
                            .sum();
                String viewsText = vodViews < 0 ? "Unavailable" : String.format(Locale.US, "%,d", vodViews);

                metrics.getChildren().setAll(
                        metricCard("Average Viewers", averageViewers, "Across tracked streams"),
                        metricCard("Current Followers", followerCount, "Latest recorded Twitch count"),
                        metricCard("VOD Views", viewsText, "Views across saved Twitch broadcasts"),
                        metricCard("Tracked Streams", trackedCount, "Streams monitored by StreamForge")
                );
            });
        }, "dashboard-metrics-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void loadTwitchLiveStatus(Label statusLabel, Label titleLabel, Label gameLabel, Label viewersLabel) {
        if (sessionToken == null || sessionToken.isBlank()) {
            statusLabel.setText("Twitch live status unavailable — sign in first.");
            return;
        }
        Thread worker = new Thread(() -> {
            BackendAuthClient.TwitchLiveResult result = backendAuthClient.getTwitchLiveStatus(sessionToken);
            Platform.runLater(() -> {
                if (!result.successful()) {
                    statusLabel.setText("Unable to retrieve Twitch live status.");
                    statusLabel.setTextFill(Color.web(MUTED));
                    titleLabel.setText(result.message());
                    gameLabel.setText("");
                    viewersLabel.setText("");
                    return;
                }
                if (result.live()) {
                    statusLabel.setText("● LIVE — " + result.displayName());
                    statusLabel.setTextFill(Color.web("#ff5757"));
                    titleLabel.setText(result.title() == null || result.title().isBlank() ? "Live stream" : result.title());
                    gameLabel.setText("Playing: " + (result.gameName() == null || result.gameName().isBlank() ? "Unknown game" : result.gameName()));
                    viewersLabel.setText("Current viewers: " + (result.viewerCount() == null ? "Unavailable" : result.viewerCount()));
                } else {
                    statusLabel.setText("● OFFLINE — " + result.displayName());
                    statusLabel.setTextFill(Color.web(MUTED));
                    titleLabel.setText("Your Twitch channel is not currently live.");
                    gameLabel.setText("");
                    viewersLabel.setText("");
                }
            });
        });
        worker.setDaemon(true);
        worker.start();
    }

    private VBox createSidebar(User user, String selectedPage) {
        VBox sidebar = new VBox(25);
        sidebar.setPadding(new Insets(28, 16, 20, 16));
        sidebar.setPrefWidth(225);
        sidebar.setMinWidth(210);
        sidebar.setStyle("-fx-background-color: " + SIDEBAR + ";");

        Label logo = new Label("⚡ StreamForge");
        logo.setFont(Font.font("Arial", FontWeight.BOLD, 21));
        logo.setTextFill(Color.web("#b18aff"));

        VBox navigation = new VBox(10);
        Label workspace = smallLabel("WORKSPACE");

        Button dashboard = navButton("▦   Dashboard", selectedPage.equals("Dashboard"));
        Button streams = navButton("▷   Streams", selectedPage.equals("Streams"));
        Button analytics = navButton("▥   Analytics", selectedPage.equals("Analytics"));
        Button recommendations = navButton("✧   Recommendations", selectedPage.equals("Recommendations"));
        Button clips = navButton("◇   Clips", selectedPage.equals("Clips"));
        Button schedule = navButton("▢   Schedule", selectedPage.equals("Schedule"));
        Button goals = navButton("◎   Goals", selectedPage.equals("Goals"));
        Button settings = navButton("⚙   Settings", selectedPage.equals("Settings"));

        dashboard.setOnAction(e -> showDashboard(user));
        streams.setOnAction(e -> showSection(user, "Streams"));
        analytics.setOnAction(e -> showSection(user, "Analytics"));
        recommendations.setOnAction(e -> showSection(user, "Recommendations"));
        clips.setOnAction(e -> showSection(user, "Clips"));
        schedule.setOnAction(e -> showSection(user, "Schedule"));
        goals.setOnAction(e -> showSection(user, "Goals"));
        settings.setOnAction(e -> showSection(user, "Settings"));

        navigation.getChildren().addAll(
                workspace, dashboard, streams, analytics,
                recommendations, clips, schedule, goals, settings
        );

        Region sidebarSpacer = new Region();
        VBox.setVgrow(sidebarSpacer, Priority.ALWAYS);

        Label profile = new Label("●  " + user.getUsername() + "\n     Creator Account");
        profile.setTextFill(Color.web(TEXT));
        profile.setFont(Font.font("Arial", 13));

        Button signOut = navButton("↪   Sign out", false);
        signOut.setOnAction(e -> {
            if (sessionToken != null) {
                backendAuthClient.logout(sessionToken);
                sessionToken = null;
            }
            currentUser = null;
            showLoginScreen(null);
        });

        sidebar.getChildren().addAll(logo, navigation, sidebarSpacer, profile, signOut);
        return sidebar;
    }

    private void showSection(User user, String section) {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: " + BACKGROUND + ";");
        root.setLeft(createSidebar(user, section));

        VBox content = new VBox(22);
        content.setPadding(new Insets(36));

        Label eyebrow = new Label("STREAMFORGE WORKSPACE");
        eyebrow.setTextFill(Color.web(PURPLE));
        eyebrow.setFont(Font.font("Arial", FontWeight.BOLD, 11));

        Label title = new Label(section);
        title.setTextFill(Color.web(TEXT));
        title.setFont(Font.font("Arial", FontWeight.BOLD, 28));

        Label description = new Label(sectionDescription(section));
        description.setTextFill(Color.web(MUTED));
        description.setFont(Font.font(13));
        description.setWrapText(true);

        VBox intro = new VBox(8, eyebrow, title, description);
        content.getChildren().add(intro);

        switch (section) {
            case "Streams" -> buildStreamsPage(content);
            case "Analytics" -> buildAnalyticsPage(content);
            case "Recommendations" -> buildRecommendationsPage(content);
            case "Clips" -> buildClipsPage(content);
            case "Schedule" -> buildSchedulePage(content);
            case "Goals" -> buildGoalsPage(content);
            case "Settings" -> buildSettingsPage(content, user);
            default -> content.getChildren().add(emptyState(
                    "Section not found", "Choose a section from the navigation."
            ));
        }

        root.setCenter(wrapInScrollPane(content));
        primaryStage.setScene(new Scene(root, 1440, 900));
        primaryStage.setTitle("StreamForge | " + section);
    }

    private String sectionDescription(String section) {
        return switch (section) {
            case "Streams" -> "Review your past broadcasts and track how each stream performs.";
            case "Analytics" -> "Understand your audience, growth, and content performance.";
            case "Recommendations" -> "Turn your creator data into practical next steps.";
            case "Clips" -> "Keep track of memorable moments and content worth sharing.";
            case "Schedule" -> "Plan upcoming broadcasts and build a consistent streaming routine.";
            case "Goals" -> "Set creator goals and track your progress using your recorded Twitch data.";
            case "Settings" -> "Manage your StreamForge account and application preferences.";
            default -> "";
        };
    }

    private void buildStreamsPage(VBox content) {
        Label status = new Label("Loading stream history...");
        status.setTextFill(Color.web(MUTED));

        TableView<BackendAuthClient.StreamHistoryRecord> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No saved streams found. Connect Twitch and stream to begin tracking."));
        table.setFixedCellSize(42);
        table.setStyle("-fx-background-color: " + CARD + "; -fx-control-inner-background: " + CARD + "; " +
                "-fx-background-radius: 12; -fx-border-color: #292938; -fx-border-radius: 12; " +
                "-fx-table-cell-border-color: #28283a; -fx-selection-bar: #3b3159; -fx-selection-bar-non-focused: #302941;");

        TableColumn<BackendAuthClient.StreamHistoryRecord, String> titleCol = new TableColumn<>("Stream");
        titleCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                safeText(data.getValue().streamTitle(), "Untitled stream")));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> gameCol = new TableColumn<>("Game");
        gameCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                safeText(data.getValue().gameName(), "Unknown game")));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> dateCol = new TableColumn<>("Started");
        dateCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                formatEasternDate(data.getValue().startedAt())));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> durationCol = new TableColumn<>("Duration");
        durationCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                formatDuration(data.getValue().durationSeconds())));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> avgCol = new TableColumn<>("Average");
        avgCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                "imported".equalsIgnoreCase(data.getValue().streamSource()) ? "Not recorded"
                        : String.valueOf(data.getValue().averageViewers())));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> peakCol = new TableColumn<>("Peak");
        peakCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                "imported".equalsIgnoreCase(data.getValue().streamSource()) ? "Not recorded"
                        : String.valueOf(data.getValue().peakViewers())));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> samplesCol = new TableColumn<>("Samples");
        samplesCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                "imported".equalsIgnoreCase(data.getValue().streamSource()) ? "Not recorded"
                        : String.valueOf(data.getValue().viewerSamples())));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> viewsCol = new TableColumn<>("VOD Views");
        viewsCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().videoViews() == null ? "—" : String.valueOf(data.getValue().videoViews())));
        TableColumn<BackendAuthClient.StreamHistoryRecord, String> sourceCol = new TableColumn<>("Source");
        sourceCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                "imported".equalsIgnoreCase(data.getValue().streamSource()) ? "Twitch VOD" : "Tracked"));

        table.getColumns().addAll(titleCol, gameCol, dateCol, durationCol, avgCol, peakCol, samplesCol, viewsCol, sourceCol);
        table.setRowFactory(tv -> {
            TableRow<BackendAuthClient.StreamHistoryRecord> row = new TableRow<>();
            row.setStyle("-fx-background-color: " + CARD + "; -fx-text-fill: " + TEXT + ";");
            row.setOnMouseEntered(e -> { if (!row.isEmpty()) row.setStyle("-fx-background-color: #202033;"); });
            row.setOnMouseExited(e -> { if (!row.isEmpty()) row.setStyle("-fx-background-color: " + CARD + ";"); });
            return row;
        });

        Button refresh = new Button("↻  Refresh");
        refresh.setOnAction(e -> loadStreamHistory(table, status, content));
        refresh.setStyle("-fx-background-color: " + PURPLE + "; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 8; -fx-padding: 9 16;");
        Button sync = new Button("↓  Sync Past Broadcasts");
        sync.setOnAction(e -> syncPastBroadcasts(table, status, content));
        sync.setStyle("-fx-background-color: #202033; -fx-text-fill: white; -fx-background-radius: 8; -fx-padding: 9 16; -fx-border-color: #343449; -fx-border-radius: 8;");
        HBox top = new HBox(12, refresh, sync, status);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(2, 0, 6, 0));

        VBox explanation = new VBox(12);
        explanation.setPadding(new Insets(18));
        explanation.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 13; " +
                "-fx-border-color: #292938; -fx-border-radius: 13;");
        Label infoTitle = new Label("Understanding your stream history");
        infoTitle.setTextFill(Color.web(TEXT));
        infoTitle.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        Label intro = new Label("This table combines streams monitored by StreamForge while you were live and past broadcasts imported from Twitch. Imported VODs contain Twitch-provided details; viewer analytics are only shown when StreamForge actually collected them.");
        intro.setTextFill(Color.web(MUTED)); intro.setWrapText(true);
        GridPane definitions = new GridPane();
        definitions.setHgap(20);
        definitions.setVgap(12);
        definitions.setMaxWidth(Double.MAX_VALUE);
        definitions.setPrefWidth(Double.MAX_VALUE);
        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(130);
        labelColumn.setPrefWidth(150);
        labelColumn.setMaxWidth(180);
        ColumnConstraints descriptionColumn = new ColumnConstraints();
        descriptionColumn.setPercentWidth(100);
        descriptionColumn.setHgrow(Priority.ALWAYS);
        definitions.getColumnConstraints().addAll(labelColumn, descriptionColumn);
        String[][] items = {
                {"Stream", "The broadcast title saved for this stream. It helps identify which content or topic you streamed."},
                {"Game", "The game or category associated with the broadcast. If Twitch did not provide it, the table may show Unknown game."},
                {"Started", "The date and time the stream began, displayed in Eastern Time."},
                {"Duration", "How long the broadcast lasted, formatted in hours and minutes when needed."},
                {"Average", "The average concurrent viewers measured from StreamForge's viewer snapshots during a tracked stream. Imported VODs show Not recorded when this data was not collected."},
                {"Peak", "The highest concurrent-viewer count observed in the collected snapshots. It is not an estimate of historical viewers for imported VODs."},
                {"Samples", "The number of viewer snapshots StreamForge collected during that stream. More samples provide more observations across the broadcast."},
                {"VOD Views", "The view count Twitch provides for the saved broadcast video. This is a VOD total, not the number of people watching live at once."},
                {"Source", "Tracked means StreamForge monitored the live stream and collected viewer snapshots. Twitch VOD means the broadcast was imported from Twitch; live analytics may not be available."}
        };
        for (int i = 0; i < items.length; i++) {
            Label term = new Label(items[i][0]); term.setTextFill(Color.web("#c7a6ff")); term.setFont(Font.font("Arial", FontWeight.BOLD, 12));
            Label desc = new Label(items[i][1]);
            desc.setTextFill(Color.web(MUTED));
            desc.setWrapText(true);
            desc.setMaxWidth(Double.MAX_VALUE);
            GridPane.setHgrow(desc, Priority.ALWAYS);
            definitions.add(term, 0, i);
            definitions.add(desc, 1, i);
        }
        explanation.setMaxWidth(Double.MAX_VALUE);
        explanation.getChildren().addAll(infoTitle, intro, definitions);

        content.getChildren().addAll(top, table, explanation);
        VBox.setVgrow(table, Priority.ALWAYS);
        loadStreamHistory(table, status, content);
    }

    private void loadStreamHistory(TableView<BackendAuthClient.StreamHistoryRecord> table,
                                  Label status, VBox content) {
        if (sessionToken == null || sessionToken.isBlank()) {
            status.setText("Your StreamForge session is unavailable. Please log in again.");
            return;
        }
        status.setText("Loading stream history...");
        Thread worker = new Thread(() -> {
            BackendAuthClient.StreamHistoryResult result = backendAuthClient.getStreamHistory(sessionToken);
            Platform.runLater(() -> {
                if (result == null || !result.successful()) {
                    status.setText(result == null ? "Could not retrieve stream history." : result.message());
                    return;
                }
                table.getItems().setAll(result.records());
                status.setText(result.records().size() + " saved stream(s)");
            });
        }, "stream-history-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void syncPastBroadcasts(TableView<BackendAuthClient.StreamHistoryRecord> table,
                                   Label status, VBox content) {
        if (sessionToken == null || sessionToken.isBlank()) {
            status.setText("Your StreamForge session is unavailable. Please log in again.");
            return;
        }
        status.setText("Syncing past Twitch broadcasts...");
        Thread worker = new Thread(() -> {
            BackendAuthClient.VideoSyncResult result = backendAuthClient.syncPastBroadcasts(sessionToken);
            Platform.runLater(() -> {
                status.setText(result.message());
                if (result.successful()) loadStreamHistory(table, status, content);
            });
        }, "twitch-video-sync");
        worker.setDaemon(true);
        worker.start();
    }

    private String formatEasternDate(String value) {
        if (value == null || value.isBlank()) return "—";
        try {
            Instant instant = Instant.parse(value);
            return DateTimeFormatter.ofPattern("M/d/yyyy h:mm a", Locale.US)
                    .withZone(ZoneId.of("America/New_York")).format(instant);
        } catch (Exception ignored) {
            return value;
        }
    }

    private String safeText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String formatDuration(long seconds) {
        if (seconds <= 0) return "—";
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        if (hours > 0) return hours + "h " + minutes + "m";
        return minutes + "m";
    }

    private void buildAnalyticsPage(VBox content) {
        VBox analyticsRoot = new VBox(18);
        analyticsRoot.setMaxWidth(Double.MAX_VALUE);

        HBox filters = new HBox(12);
        filters.setAlignment(Pos.CENTER_LEFT);
        filters.setPadding(new Insets(16));
        filters.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 14; -fx-border-color: #292938; -fx-border-radius: 14;");

        ComboBox<String> dateFilter = new ComboBox<>();
        dateFilter.getItems().addAll("All time", "Last 7 days", "Last 30 days", "Last 90 days");
        dateFilter.setValue("All time");
        styleComboBox(dateFilter);
        ComboBox<String> gameFilter = new ComboBox<>();
        gameFilter.setPromptText("All games");
        styleComboBox(gameFilter);
        ComboBox<String> durationFilter = new ComboBox<>();
        durationFilter.getItems().addAll("Any duration", "Under 1 hour", "1–2 hours", "Over 2 hours");
        durationFilter.setValue("Any duration");
        styleComboBox(durationFilter);
        Button apply = primaryButton("Apply Filters");
        Button refresh = secondaryButton("↻ Refresh Data");
        filters.getChildren().addAll(fieldLabel("DATE"), dateFilter, fieldLabel("GAME"), gameFilter, fieldLabel("LENGTH"), durationFilter, apply, refresh);

        Label status = new Label("Loading recorded stream analytics...");
        status.setTextFill(Color.web(MUTED));
        HBox metricCards = new HBox(14);
        metricCards.setAlignment(Pos.CENTER_LEFT);
        VBox viewerChartPanel = analyticsPanel("VIEWER PERFORMANCE", "Average and peak viewers across tracked streams");
        VBox gameChartPanel = analyticsPanel("GAME PERFORMANCE", "Average viewers by game");
        VBox durationChartPanel = analyticsPanel("STREAM LENGTH", "Stream duration compared with average viewers");
        HBox chartsRow = new HBox(14, viewerChartPanel, gameChartPanel);
        HBox.setHgrow(viewerChartPanel, Priority.ALWAYS); HBox.setHgrow(gameChartPanel, Priority.ALWAYS);
        HBox.setHgrow(durationChartPanel, Priority.ALWAYS);
        VBox gameRankings = analyticsPanel("BEST PERFORMING GAMES", "Ranked using recorded average viewer counts");
        VBox engagementPanel = analyticsPanel("STREAM ENGAGEMENT SCORES",
                "A score from 0–100 using viewer performance and chat activity");
        HBox unavailable = new HBox(14);
        VBox followerPanel = analyticsPanel("FOLLOWER GROWTH", "Your Twitch follower count over time");
        followerPanel.setMaxWidth(Double.MAX_VALUE);
        VBox chatPanel = analyticsPanel("CHAT ACTIVITY", "Messages received per minute during your tracked Twitch streams");
        followerPanel.setMaxWidth(Double.MAX_VALUE);
        chatPanel.setMaxWidth(Double.MAX_VALUE);
        unavailable.getChildren().addAll(followerPanel, chatPanel);
        HBox.setHgrow(followerPanel, Priority.ALWAYS); HBox.setHgrow(chatPanel, Priority.ALWAYS);

        analyticsRoot.getChildren().addAll(filters, status, metricCards, engagementPanel,
                chartsRow, durationChartPanel, gameRankings, unavailable);
        content.getChildren().add(analyticsRoot);

        apply.setOnAction(e -> refreshAnalyticsView(dateFilter, gameFilter, durationFilter, metricCards,
                engagementPanel, viewerChartPanel, gameChartPanel, durationChartPanel, gameRankings, status));
        refresh.setOnAction(e -> {
            loadAnalyticsData(dateFilter, gameFilter, durationFilter, metricCards,
                    engagementPanel, viewerChartPanel, gameChartPanel, durationChartPanel, gameRankings, status, true);
            loadFollowerSnapshots(followerPanel);
            loadChatActivity(chatPanel);
        });
        loadAnalyticsData(dateFilter, gameFilter, durationFilter, metricCards,
                engagementPanel, viewerChartPanel, gameChartPanel, durationChartPanel, gameRankings, status, false);
        loadFollowerSnapshots(followerPanel);
        loadChatActivity(chatPanel);
    }

    private VBox analyticsPanel(String eyebrow, String heading) {
        VBox panel = new VBox(12);
        panel.setPadding(new Insets(18));
        panel.setMinWidth(280);
        panel.setMaxWidth(Double.MAX_VALUE);
        panel.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 14; -fx-border-color: #292938; -fx-border-radius: 14;");
        Label label = new Label(eyebrow);
        label.setTextFill(Color.web(PURPLE)); label.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        Label title = new Label(heading);
        title.setTextFill(Color.web(TEXT)); title.setFont(Font.font("Arial", FontWeight.BOLD, 16)); title.setWrapText(true);
        panel.getChildren().addAll(label, title);
        return panel;
    }

    private void styleComboBox(ComboBox<String> box) {
        box.setPrefWidth(150);
        box.setStyle("-fx-background-color: #191923; -fx-text-fill: " + TEXT + "; -fx-border-color: #343449; -fx-border-radius: 8; -fx-background-radius: 8;");
    }

    private void loadAnalyticsData(ComboBox<String> dateFilter, ComboBox<String> gameFilter, ComboBox<String> durationFilter,
                                  HBox cards, VBox engagementPanel, VBox viewerPanel, VBox gamePanel,
                                  VBox durationPanel, VBox rankingPanel, Label status, boolean showLoading) {
        if (sessionToken == null || sessionToken.isBlank()) { status.setText("Session unavailable. Please sign in again."); return; }
        if (showLoading) status.setText("Refreshing analytics...");
        Thread worker = new Thread(() -> {
            BackendAuthClient.StreamHistoryResult result = backendAuthClient.getStreamHistory(sessionToken);
            BackendAuthClient.ViewerSnapshotResult snapshotResult =
                    backendAuthClient.getViewerSnapshots(sessionToken);
            BackendAuthClient.ChatActivityResult chatResult =
                    backendAuthClient.getChatActivity(sessionToken);
            Platform.runLater(() -> {
                if (result == null || !result.successful()) { status.setText(result == null ? "Could not retrieve stream history." : result.message()); return; }
                List<BackendAuthClient.StreamHistoryRecord> tracked = result.records().stream()
                        .filter(r -> "tracked".equalsIgnoreCase(r.streamSource()) && r.viewerSamples() > 0).toList();
                List<String> games = tracked.stream().map(r -> safeText(r.gameName(), "Unknown game")).distinct().sorted().toList();
                String previous = gameFilter.getValue();
                gameFilter.getItems().setAll("All games"); gameFilter.getItems().addAll(games);
                gameFilter.setValue(previous != null && gameFilter.getItems().contains(previous) ? previous : "All games");
                renderAnalytics(tracked, snapshotResult, chatResult, dateFilter, gameFilter, durationFilter,
                        cards, engagementPanel, viewerPanel, gamePanel, durationPanel, rankingPanel, status);
            });
        }, "analytics-data-loader"); worker.setDaemon(true); worker.start();
    }

    private void refreshAnalyticsView(ComboBox<String> dateFilter, ComboBox<String> gameFilter, ComboBox<String> durationFilter,
                                     HBox cards, VBox engagementPanel, VBox viewerPanel, VBox gamePanel,
                                VBox durationPanel, VBox rankingPanel, Label status) {
        // Fetch fresh records on filter application so this page never relies on fabricated chart values.
        loadAnalyticsData(dateFilter, gameFilter, durationFilter, cards, engagementPanel,
                viewerPanel, gamePanel, durationPanel, rankingPanel, status, true);
    }

    private void renderAnalytics(List<BackendAuthClient.StreamHistoryRecord> records,
                                 BackendAuthClient.ViewerSnapshotResult snapshotResult,
                                 BackendAuthClient.ChatActivityResult chatResult,
                                 ComboBox<String> dateFilter, ComboBox<String> gameFilter, ComboBox<String> durationFilter,
                                 HBox cards, VBox engagementPanel, VBox viewerPanel, VBox gamePanel,
                                 VBox durationPanel, VBox rankingPanel, Label status) {
        java.time.LocalDate cutoff = switch (dateFilter.getValue()) {
            case "Last 7 days" -> java.time.LocalDate.now().minusDays(7);
            case "Last 30 days" -> java.time.LocalDate.now().minusDays(30);
            case "Last 90 days" -> java.time.LocalDate.now().minusDays(90);
            default -> null;
        };
        List<BackendAuthClient.StreamHistoryRecord> filtered = records.stream().filter(r -> {
            if (cutoff != null) { try { if (Instant.parse(r.startedAt()).atZone(ZoneId.of("America/New_York")).toLocalDate().isBefore(cutoff)) return false; } catch (Exception ignored) {} }
            if (gameFilter.getValue() != null && !gameFilter.getValue().equals("All games") && !gameFilter.getValue().equals(safeText(r.gameName(), "Unknown game"))) return false;
            long seconds = r.durationSeconds();
            return switch (durationFilter.getValue()) { case "Under 1 hour" -> seconds < 3600; case "1–2 hours" -> seconds >= 3600 && seconds <= 7200; case "Over 2 hours" -> seconds > 7200; default -> true; };
        }).sorted(java.util.Comparator.comparing(r -> r.startedAt() == null ? "" : r.startedAt())).toList();

        cards.getChildren().clear();
        viewerPanel.getChildren().removeIf(n -> n instanceof Chart || n instanceof Label && ((Label)n).getText().startsWith("No "));
        gamePanel.getChildren().removeIf(n -> n instanceof Chart || n instanceof Label && ((Label)n).getText().startsWith("No "));
        durationPanel.getChildren().removeIf(n -> n instanceof Chart || n instanceof Label && ((Label)n).getText().startsWith("No "));
        rankingPanel.getChildren().removeIf(n -> n instanceof Label && ((Label)n).getText().startsWith("No ") || n instanceof VBox && n != rankingPanel.getChildren().get(0) && n != rankingPanel.getChildren().get(1));

        int count = filtered.size();
        double avg = count == 0 ? 0 : filtered.stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers).average().orElse(0);
        int peak = filtered.stream().mapToInt(BackendAuthClient.StreamHistoryRecord::peakViewers).max().orElse(0);
        long totalSeconds = filtered.stream().mapToLong(BackendAuthClient.StreamHistoryRecord::durationSeconds).sum();
        cards.getChildren().addAll(metricCard("Tracked Streams", String.valueOf(count), "Eligible streams in current filters"),
                metricCard("Average Viewers", count == 0 ? "—" : String.format(Locale.US, "%.1f", avg), "Average across selected streams"),
                metricCard("Peak Viewers", count == 0 ? "—" : String.valueOf(peak), "Highest recorded peak"),
                metricCard("Total Stream Time", count == 0 ? "—" : formatDuration(totalSeconds), "Duration of selected streams"));

        renderEngagementScores(engagementPanel, filtered, chatResult);

        if (filtered.isEmpty()) {
            Label empty = new Label("No tracked streams match these filters yet."); empty.setTextFill(Color.web(MUTED));
            viewerPanel.getChildren().add(empty); gamePanel.getChildren().add(new Label("No game data for these filters."));
            durationPanel.getChildren().add(new Label("No duration data for these filters.")); rankingPanel.getChildren().add(new Label("No games to rank yet."));
            status.setText("No tracked streams match the selected filters."); return;
        }
        // Plot the actual timestamped viewer readings returned by the backend.
        if (snapshotResult == null || !snapshotResult.successful()) {
            Label snapshotError = new Label(snapshotResult == null
                    ? "Viewer timeline could not be loaded."
                    : "Viewer timeline unavailable: " + snapshotResult.message());
            snapshotError.setTextFill(Color.web("#e5a550"));
            snapshotError.setWrapText(true);
            viewerPanel.getChildren().add(snapshotError);
        } else {
            java.util.Set<String> eligibleStreamIds = filtered.stream()
                    .map(BackendAuthClient.StreamHistoryRecord::twitchStreamId)
                    .filter(id -> id != null && !id.isBlank())
                    .collect(java.util.stream.Collectors.toSet());

            List<BackendAuthClient.ViewerSnapshotRecord> visibleSnapshots =
                    snapshotResult.snapshots().stream()
                            .filter(s -> eligibleStreamIds.contains(s.twitchStreamId()))
                            .filter(s -> {
                                if (s.capturedAt() == null || s.capturedAt().isBlank()) return false;
                                try {
                                    java.time.LocalDate snapshotDate = Instant.parse(s.capturedAt())
                                            .atZone(ZoneId.of("America/New_York")).toLocalDate();
                                    return cutoff == null || !snapshotDate.isBefore(cutoff);
                                } catch (Exception ignored) {
                                    return false;
                                }
                            })
                            .sorted(java.util.Comparator.comparing(
                                    BackendAuthClient.ViewerSnapshotRecord::capturedAt))
                            .toList();

            if (visibleSnapshots.isEmpty()) {
                Label noSnapshots = new Label(
                        "No timestamped viewer readings are available for these filters yet. " +
                        "Keep StreamForge running while you are live to collect more readings.");
                noSnapshots.setTextFill(Color.web(MUTED));
                noSnapshots.setWrapText(true);
                viewerPanel.getChildren().add(noSnapshots);
            } else {
                CategoryAxis timeAxis = new CategoryAxis();
                NumberAxis viewerAxis = new NumberAxis();
                timeAxis.setLabel("Captured time (Eastern)");
                viewerAxis.setLabel("Concurrent viewers");
                timeAxis.setTickLabelFill(Color.web(MUTED));
                viewerAxis.setTickLabelFill(Color.web(MUTED));

                LineChart<String, Number> timeline = new LineChart<>(timeAxis, viewerAxis);
                timeline.setTitle("");
                timeline.setLegendVisible(true);
                timeline.setAnimated(false);
                timeline.setCreateSymbols(true);
                timeline.setPrefHeight(340);
                timeline.setMinHeight(300);
                timeline.setStyle("-fx-background-color: transparent;");

                java.util.Map<String, XYChart.Series<String, Number>> seriesByStream =
                        new java.util.LinkedHashMap<>();
                for (BackendAuthClient.ViewerSnapshotRecord snapshot : visibleSnapshots) {
                    String streamId = snapshot.twitchStreamId();
                    XYChart.Series<String, Number> streamSeries =
                            seriesByStream.computeIfAbsent(streamId, id -> {
                                XYChart.Series<String, Number> created = new XYChart.Series<>();
                                created.setName(safeText(snapshot.streamTitle(), "Stream")
                                        + " · " + safeText(snapshot.gameName(), "Unknown game"));
                                return created;
                            });

                    String timeLabel;
                    try {
                        timeLabel = DateTimeFormatter.ofPattern("M/d h:mm:ss a", Locale.US)
                                .withZone(ZoneId.of("America/New_York"))
                                .format(Instant.parse(snapshot.capturedAt()));
                    } catch (Exception ignored) {
                        timeLabel = snapshot.capturedAt();
                    }

                    XYChart.Data<String, Number> point =
                            new XYChart.Data<>(timeLabel, snapshot.viewerCount());
                    String tooltipText = "Viewers: " + snapshot.viewerCount()
                            + "\nTime: " + timeLabel
                            + "\nStream: " + safeText(snapshot.streamTitle(), "Untitled stream")
                            + "\nGame: " + safeText(snapshot.gameName(), "Unknown game");
                    point.nodeProperty().addListener((obs, oldNode, node) -> {
                        if (node != null) Tooltip.install(node, new Tooltip(tooltipText));
                    });
                    streamSeries.getData().add(point);
                }

                timeline.getData().addAll(seriesByStream.values());
                viewerPanel.getChildren().add(timeline);

                Label timelineNote = new Label(visibleSnapshots.size()
                        + " actual viewer reading(s) · timestamps shown in Eastern Time");
                timelineNote.setTextFill(Color.web(MUTED));
                timelineNote.setFont(Font.font(11));
                viewerPanel.getChildren().add(timelineNote);
            }
        }

        java.util.Map<String, List<BackendAuthClient.StreamHistoryRecord>> byGame = filtered.stream().collect(java.util.stream.Collectors.groupingBy(r -> safeText(r.gameName(), "Unknown game")));
        List<java.util.Map.Entry<String, List<BackendAuthClient.StreamHistoryRecord>>> ranked = byGame.entrySet().stream().sorted((a,b) -> Double.compare(b.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers).average().orElse(0), a.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers).average().orElse(0))).toList();
        CategoryAxis gx = new CategoryAxis(); NumberAxis gy = new NumberAxis(); gx.setTickLabelFill(Color.web(MUTED)); gy.setTickLabelFill(Color.web(MUTED));
        BarChart<String, Number> gameChart = new BarChart<>(gx, gy); gameChart.setLegendVisible(false); gameChart.setAnimated(false); gameChart.setPrefHeight(280);
        XYChart.Series<String, Number> gameSeries = new XYChart.Series<>();
        for (var entry : ranked) gameSeries.getData().add(new XYChart.Data<>(entry.getKey(), entry.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers).average().orElse(0)));
        gameChart.getData().add(gameSeries); gamePanel.getChildren().add(gameChart);

        CategoryAxis dx = new CategoryAxis(); NumberAxis dy = new NumberAxis(); dx.setTickLabelFill(Color.web(MUTED)); dy.setTickLabelFill(Color.web(MUTED));
        BarChart<String, Number> durationChart = new BarChart<>(dx, dy); durationChart.setLegendVisible(false); durationChart.setAnimated(false); durationChart.setPrefHeight(250);
        XYChart.Series<String, Number> durationSeries = new XYChart.Series<>();
        for (var r : filtered) durationSeries.getData().add(new XYChart.Data<>(formatDuration(r.durationSeconds()) + " · " + formatEasternDate(r.startedAt()), r.averageViewers()));
        durationChart.getData().add(durationSeries); durationPanel.getChildren().add(durationChart);
        for (int i = 0; i < ranked.size(); i++) { var entry = ranked.get(i); double gameAvg = entry.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers).average().orElse(0); VBox rankCard = infoCard("#" + (i + 1) + "  " + entry.getKey(), String.format(Locale.US, "%.1f average viewers  ·  %d tracked stream(s)", gameAvg, entry.getValue().size())); rankCard.setMaxWidth(Double.MAX_VALUE); rankingPanel.getChildren().add(rankCard); }
        status.setText("Showing " + count + " tracked stream(s). Viewer Trend plots individual timestamped readings; other charts summarize recorded stream analytics."); status.setTextFill(Color.web(MUTED));
    }

    // ------------------------- ENGAGEMENT SCORES -------------------------

    private void renderEngagementScores(
            VBox panel,
            List<BackendAuthClient.StreamHistoryRecord> streams,
            BackendAuthClient.ChatActivityResult chatResult) {

        while (panel.getChildren().size() > 2) {
            panel.getChildren().remove(2);
        }

        if (streams.isEmpty()) {
            Label empty = new Label("No tracked streams are available for scoring with these filters.");
            empty.setTextFill(Color.web(MUTED));
            panel.getChildren().add(empty);
            return;
        }

        java.util.Map<String, Integer> messagesByStream = new java.util.HashMap<>();
        if (chatResult != null && chatResult.successful()) {
            for (BackendAuthClient.ChatActivityRecord record : chatResult.records()) {
                if (record.twitchStreamId() != null && !record.twitchStreamId().isBlank()) {
                    messagesByStream.merge(record.twitchStreamId(),
                            Math.max(0, record.messageCount()), Integer::sum);
                }
            }
        }

        int maxAverageViewers = streams.stream()
                .mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                .max().orElse(0);

        double maxChatRate = streams.stream()
                .filter(stream -> messagesByStream.containsKey(stream.twitchStreamId()))
                .mapToDouble(stream -> {
                    double minutes = Math.max(1.0, stream.durationSeconds() / 60.0);
                    return messagesByStream.get(stream.twitchStreamId()) / minutes;
                }).max().orElse(0);

        GridPane table = new GridPane();
        table.setHgap(18);
        table.setVgap(12);
        table.setPadding(new Insets(8, 0, 4, 0));
        table.setMaxWidth(Double.MAX_VALUE);
        ColumnConstraints streamColumn = new ColumnConstraints();
        streamColumn.setPercentWidth(42);
        ColumnConstraints scoreColumn = new ColumnConstraints();
        scoreColumn.setPercentWidth(18);
        ColumnConstraints viewerColumn = new ColumnConstraints();
        viewerColumn.setPercentWidth(20);
        ColumnConstraints chatColumn = new ColumnConstraints();
        chatColumn.setPercentWidth(20);
        table.getColumnConstraints().addAll(streamColumn, scoreColumn, viewerColumn, chatColumn);

        String[] headings = {"STREAM", "SCORE", "AVG. VIEWERS", "CHAT / MIN"};
        for (int col = 0; col < headings.length; col++) {
            Label heading = new Label(headings[col]);
            heading.setTextFill(Color.web(PURPLE));
            heading.setFont(Font.font("Arial", FontWeight.BOLD, 10));
            table.add(heading, col, 0);
        }

        List<EngagementScoreRow> scoreRows = new java.util.ArrayList<>();
        for (BackendAuthClient.StreamHistoryRecord stream : streams) {
            String id = stream.twitchStreamId();
            boolean hasChat = chatResult != null && chatResult.successful()
                    && id != null && messagesByStream.containsKey(id);
            double viewerRate = maxAverageViewers <= 0 ? 0
                    : Math.max(0, stream.averageViewers()) * 100.0 / maxAverageViewers;
            double chatRate = 0;
            if (hasChat && stream.durationSeconds() > 0) {
                chatRate = messagesByStream.get(id) / (stream.durationSeconds() / 60.0);
            }

            double score = hasChat
                    ? (viewerRate * 0.5) + (maxChatRate <= 0 ? 0 : (chatRate * 100.0 / maxChatRate) * 0.5)
                    : viewerRate;
            scoreRows.add(new EngagementScoreRow(stream, Math.round(score), hasChat, chatRate));
        }

        scoreRows.sort(java.util.Comparator.comparingLong(EngagementScoreRow::score).reversed());

        int row = 1;
        for (EngagementScoreRow item : scoreRows) {
            BackendAuthClient.StreamHistoryRecord stream = item.stream();
            Label streamName = new Label(safeText(stream.streamTitle(), "Untitled stream")
                    + " · " + safeText(stream.gameName(), "Unknown game"));
            streamName.setTextFill(Color.web(TEXT));
            streamName.setWrapText(true);

            Label score = new Label(item.hasChat()
                    ? item.score() + " / 100"
                    : item.score() + " / 100*");
            score.setTextFill(Color.web(item.hasChat() ? "#8ee6bd" : "#e5b45c"));
            score.setFont(Font.font("Arial", FontWeight.BOLD, 14));

            Label viewers = new Label(String.valueOf(stream.averageViewers()));
            viewers.setTextFill(Color.web(MUTED));

            Label chat = new Label(item.hasChat()
                    ? String.format(Locale.US, "%.2f", item.chatRate())
                    : "Not recorded");
            chat.setTextFill(Color.web(MUTED));

            table.add(streamName, 0, row);
            table.add(score, 1, row);
            table.add(viewers, 2, row);
            table.add(chat, 3, row);
            row++;
        }

        Label explanation = new Label(
                chatResult == null || !chatResult.successful()
                        ? "Chat data could not be loaded. Scores use viewer performance only and are marked partial."
                        : "*Partial score: no chat records were available for that stream. Scores compare streams in the current filters; they are not universal ratings.");
        explanation.setTextFill(Color.web(MUTED));
        explanation.setFont(Font.font(11));
        explanation.setWrapText(true);

        Label formula = new Label(
                "Full score: 50% viewer performance + 50% chat messages per minute. Each part is scaled against the highest value in the selected streams.");
        formula.setTextFill(Color.web(MUTED));
        formula.setFont(Font.font(11));
        formula.setWrapText(true);

        panel.getChildren().addAll(table, formula, explanation);
    }

    private record EngagementScoreRow(
            BackendAuthClient.StreamHistoryRecord stream,
            long score,
            boolean hasChat,
            double chatRate) {}

    // ------------------------- FOLLOWER GROWTH -------------------------

    private void loadFollowerSnapshots(VBox followerPanel) {
        followerPanel.getChildren().removeIf(node ->
                node instanceof Chart || node instanceof Label && (
                        ((Label) node).getText().startsWith("Loading")
                                || ((Label) node).getText().startsWith("Current followers:")
                                || ((Label) node).getText().startsWith("No follower")
                                || ((Label) node).getText().startsWith("Follower data")
                                || ((Label) node).getText().startsWith("Unable to")
                                || ((Label) node).getText().startsWith("Collected")
                ));

        Label loading = new Label("Loading your Twitch follower history...");
        loading.setTextFill(Color.web(MUTED));
        followerPanel.getChildren().add(loading);

        if (sessionToken == null || sessionToken.isBlank()) {
            loading.setText("Follower data is unavailable. Please sign in again.");
            return;
        }

        Thread worker = new Thread(() -> {
            BackendAuthClient.FollowerSnapshotResult result =
                    backendAuthClient.getFollowerSnapshots(sessionToken);

            Platform.runLater(() -> {
                followerPanel.getChildren().remove(loading);

                if (result == null || !result.successful()) {
                    Label error = new Label(result == null
                            ? "Unable to retrieve follower data."
                            : "Unable to retrieve follower data: " + result.message());
                    error.setTextFill(Color.web("#e5a550"));
                    error.setWrapText(true);
                    followerPanel.getChildren().add(error);
                    return;
                }

                List<BackendAuthClient.FollowerSnapshotRecord> snapshots =
                        result.snapshots().stream()
                                .filter(snapshot -> snapshot.capturedAt() != null
                                        && !snapshot.capturedAt().isBlank())
                                .sorted(java.util.Comparator.comparing(
                                        BackendAuthClient.FollowerSnapshotRecord::capturedAt))
                                .toList();

                if (snapshots.isEmpty()) {
                    Label empty = new Label(
                            "No follower snapshots have been collected yet. Keep StreamForge running to begin building your growth history.");
                    empty.setTextFill(Color.web(MUTED));
                    empty.setWrapText(true);
                    followerPanel.getChildren().add(empty);
                    return;
                }

                BackendAuthClient.FollowerSnapshotRecord latest =
                        snapshots.get(snapshots.size() - 1);

                Label currentCount = new Label("Current followers: "
                        + String.format(Locale.US, "%,d", latest.followerCount()));
                currentCount.setTextFill(Color.web(TEXT));
                currentCount.setFont(Font.font("Arial", FontWeight.BOLD, 22));
                followerPanel.getChildren().add(currentCount);

                int firstCount = snapshots.get(0).followerCount();
                int latestCount = latest.followerCount();
                int netChange = latestCount - firstCount;
                String netChangeText = (netChange > 0 ? "+" : "")
                        + String.format(Locale.US, "%,d", netChange);
                String growthPercent = firstCount > 0
                        ? String.format(Locale.US, "%+.2f%%", (netChange * 100.0) / firstCount)
                        : "Not available";
                String growthStatus = netChange > 0 ? "Growing"
                        : netChange < 0 ? "Declining" : "No change";

                HBox growthMetrics = new HBox(12);
                growthMetrics.getChildren().addAll(
                        metricCard("Net Follower Change", netChangeText,
                                "Since first saved snapshot"),
                        metricCard("Growth Percentage", growthPercent,
                                "Compared with starting count"),
                        metricCard("Growth Status", growthStatus,
                                snapshots.size() < 2 ? "Need another snapshot" : "Based on recorded history")
                );
                followerPanel.getChildren().add(growthMetrics);

                int lastIndex = Math.max(1, snapshots.size() - 1);
                int labelStep = Math.max(1, (int) Math.ceil(lastIndex / 6.0));

                NumberAxis timeAxis = new NumberAxis(0, lastIndex, labelStep);
                NumberAxis followerAxis = new NumberAxis();
                timeAxis.setLabel("Captured time (Eastern)");
                followerAxis.setLabel("Followers");
                timeAxis.setTickLabelFill(Color.web(MUTED));
                followerAxis.setTickLabelFill(Color.web(MUTED));
                timeAxis.setMinorTickVisible(false);
                timeAxis.setForceZeroInRange(true);
                timeAxis.setTickLabelFormatter(new StringConverter<Number>() {
                    @Override
                    public String toString(Number value) {
                        int index = Math.max(0, Math.min(snapshots.size() - 1,
                                (int) Math.round(value.doubleValue())));
                        String capturedAt = snapshots.get(index).capturedAt();
                        try {
                            return DateTimeFormatter.ofPattern("M/d h:mm a", Locale.US)
                                    .withZone(ZoneId.of("America/New_York"))
                                    .format(Instant.parse(capturedAt));
                        } catch (Exception ignored) {
                            return capturedAt;
                        }
                    }

                    @Override
                    public Number fromString(String value) {
                        return 0;
                    }
                });

                LineChart<Number, Number> chart =
                        new LineChart<>(timeAxis, followerAxis);
                chart.setTitle("");
                chart.setLegendVisible(false);
                chart.setAnimated(false);
                chart.setCreateSymbols(false);
                chart.setAlternativeColumnFillVisible(false);
                chart.setAlternativeRowFillVisible(false);
                chart.setHorizontalGridLinesVisible(true);
                chart.setVerticalGridLinesVisible(false);
                chart.setPrefHeight(300);
                chart.setMinHeight(260);
                chart.setStyle("-fx-background-color: transparent;");

                XYChart.Series<Number, Number> series = new XYChart.Series<>();
                series.setName("Twitch followers");

                for (int i = 0; i < snapshots.size(); i++) {
                    BackendAuthClient.FollowerSnapshotRecord snapshot = snapshots.get(i);
                    series.getData().add(new XYChart.Data<>(
                            i, snapshot.followerCount()));
                }

                chart.getData().add(series);
                followerPanel.getChildren().add(chart);

                Label note;
                if (snapshots.size() == 1) {
                    note = new Label("1 real snapshot collected. Growth comparisons will become available after the next scheduled collection.");
                } else {
                    note = new Label(snapshots.size() + " real snapshots collected · Change since first snapshot: "
                            + netChangeText + " followers · Times shown in Eastern Time");
                }
                note.setTextFill(Color.web(MUTED));
                note.setFont(Font.font(11));
                note.setWrapText(true);
                followerPanel.getChildren().add(note);
            });
        }, "follower-snapshot-loader");

        worker.setDaemon(true);
        worker.start();
    }


    // ------------------------- CHAT ACTIVITY -------------------------

    private void loadChatActivity(VBox chatPanel) {
        chatPanel.getChildren().removeIf(node ->
                node instanceof Chart
                        || node instanceof Label && (
                        ((Label) node).getText().startsWith("Loading")
                                || ((Label) node).getText().startsWith("No chat")
                                || ((Label) node).getText().startsWith("Unable to")
                                || ((Label) node).getText().startsWith("Collected")
                ));

        Label loading = new Label("Loading your Twitch chat activity...");
        loading.setTextFill(Color.web(MUTED));
        chatPanel.getChildren().add(loading);

        if (sessionToken == null || sessionToken.isBlank()) {
            loading.setText("Chat activity is unavailable. Please sign in again.");
            return;
        }

        Thread worker = new Thread(() -> {
            BackendAuthClient.ChatActivityResult result =
                    backendAuthClient.getChatActivity(sessionToken);

            Platform.runLater(() -> {
                chatPanel.getChildren().remove(loading);

                if (result == null || !result.successful()) {
                    Label error = new Label(result == null
                            ? "Unable to retrieve chat activity."
                            : "Unable to retrieve chat activity: " + result.message());
                    error.setTextFill(Color.web("#e5a550"));
                    error.setWrapText(true);
                    chatPanel.getChildren().add(error);
                    return;
                }

                List<BackendAuthClient.ChatActivityRecord> records =
                        result.records().stream()
                                .filter(record -> record.minuteBucket() != null
                                        && !record.minuteBucket().isBlank())
                                .sorted(java.util.Comparator.comparing(
                                        BackendAuthClient.ChatActivityRecord::minuteBucket))
                                .toList();

                if (records.isEmpty()) {
                    Label empty = new Label(
                            "No chat activity has been collected yet. Start a Twitch stream with StreamForge running. New chat data will appear as messages are received.");
                    empty.setTextFill(Color.web(MUTED));
                    empty.setWrapText(true);
                    chatPanel.getChildren().add(empty);
                    return;
                }

                int totalMessages = records.stream()
                        .mapToInt(BackendAuthClient.ChatActivityRecord::messageCount)
                        .sum();
                int peakMessages = records.stream()
                        .mapToInt(BackendAuthClient.ChatActivityRecord::messageCount)
                        .max().orElse(0);

                Label summary = new Label(String.format(Locale.US,
                        "Total messages: %,d    ·    Peak per minute: %,d    ·    Recorded minutes: %,d",
                        totalMessages, peakMessages, records.size()));
                summary.setTextFill(Color.web(TEXT));
                summary.setFont(Font.font("Arial", FontWeight.BOLD, 14));
                summary.setWrapText(true);
                chatPanel.getChildren().add(summary);

                CategoryAxis timeAxis = new CategoryAxis();
                NumberAxis messageAxis = new NumberAxis();
                timeAxis.setLabel("Time (Eastern)");
                messageAxis.setLabel("Chat messages per minute");
                timeAxis.setTickLabelFill(Color.web(MUTED));
                messageAxis.setTickLabelFill(Color.web(MUTED));

                LineChart<String, Number> chart =
                        new LineChart<>(timeAxis, messageAxis);
                chart.setLegendVisible(false);
                chart.setAnimated(false);
                chart.setCreateSymbols(false);
                chart.setPrefHeight(300);
                chart.setMinHeight(260);
                chart.setStyle("-fx-background-color: transparent;");

                XYChart.Series<String, Number> series = new XYChart.Series<>();
                series.setName("Messages per minute");

                for (BackendAuthClient.ChatActivityRecord record : records) {
                    String timeLabel;
                    try {
                        timeLabel = DateTimeFormatter.ofPattern("M/d h:mm a", Locale.US)
                                .withZone(ZoneId.of("America/New_York"))
                                .format(Instant.parse(record.minuteBucket()));
                    } catch (Exception ignored) {
                        timeLabel = record.minuteBucket();
                    }

                    XYChart.Data<String, Number> point =
                            new XYChart.Data<>(timeLabel, record.messageCount());
                    String tooltipText = "Messages: " + record.messageCount()
                            + "\\nTime: " + timeLabel;
                    point.nodeProperty().addListener((obs, oldNode, node) -> {
                        if (node != null) {
                            Tooltip.install(node, new Tooltip(tooltipText));
                        }
                    });
                    series.getData().add(point);
                }

                chart.getData().add(series);
                chatPanel.getChildren().add(chart);

                Label note = new Label(
                        records.size() + " minute bucket(s) collected. StreamForge stores message counts only, not chat message text or usernames. Times shown in Eastern Time.");
                note.setTextFill(Color.web(MUTED));
                note.setFont(Font.font(11));
                note.setWrapText(true);
                chatPanel.getChildren().add(note);
            });
        }, "chat-activity-loader");

        worker.setDaemon(true);
        worker.start();
    }

    private void buildRecommendationsPage(VBox content) {
        VBox recommendationRoot = new VBox(20);
        recommendationRoot.setMaxWidth(Double.MAX_VALUE);

        VBox hero = new VBox(10);
        hero.setPadding(new Insets(24));
        hero.setMaxWidth(Double.MAX_VALUE);
        hero.setStyle("-fx-background-color: linear-gradient(to right, #211735, #151520); -fx-background-radius: 18; -fx-border-color: #49336b; -fx-border-radius: 18;");

        Label eyebrow = new Label("CREATOR GROWTH INTELLIGENCE");
        eyebrow.setTextFill(Color.web("#b99aff"));
        eyebrow.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        Label heading = new Label("Make your next stream a smarter one.");
        heading.setTextFill(Color.web(TEXT));
        heading.setFont(Font.font("Arial", FontWeight.BOLD, 25));
        heading.setWrapText(true);
        Label intro = new Label("StreamForge looks for patterns in your actual stream history, viewer samples, chat activity, and channel growth — then turns those patterns into practical experiments.");
        intro.setTextFill(Color.web("#c1bdd0"));
        intro.setWrapText(true);
        intro.setMaxWidth(850);
        hero.getChildren().addAll(eyebrow, heading, intro);

        HBox actions = new HBox(12);
        actions.setAlignment(Pos.CENTER_LEFT);
        Button refresh = primaryButton("↻  Analyze My Data");
        Label status = new Label("Preparing your creator insights...");
        status.setTextFill(Color.web(MUTED));
        status.setWrapText(true);
        actions.getChildren().addAll(refresh, status);

        HBox summary = new HBox(12);
        summary.setMaxWidth(Double.MAX_VALUE);
        VBox results = new VBox(14);
        results.setMaxWidth(Double.MAX_VALUE);
        recommendationRoot.getChildren().addAll(hero, actions, summary,
                sectionHeading("YOUR GROWTH PLAYBOOK", "Evidence-backed insights and the next moves to test."), results);
        content.getChildren().add(recommendationRoot);

        refresh.setOnAction(e -> loadRecommendations(results, status, refresh, summary));
        loadRecommendations(results, status, refresh, summary);
    }

    private HBox sectionHeading(String titleText, String subtitleText) {
        HBox box = new HBox(8);
        box.setAlignment(Pos.CENTER_LEFT);
        VBox text = new VBox(3);
        Label title = new Label(titleText);
        title.setTextFill(Color.web(PURPLE));
        title.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        Label subtitle = new Label(subtitleText);
        subtitle.setTextFill(Color.web(MUTED));
        subtitle.setWrapText(true);
        text.getChildren().addAll(title, subtitle);
        box.getChildren().add(text);
        return box;
    }

    private VBox recommendationMetric(String title, String value, String note) {
        VBox card = new VBox(7);
        card.setPadding(new Insets(16));
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMinWidth(130);
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 13; -fx-border-color: #302b40; -fx-border-radius: 13;");
        Label label = new Label(title.toUpperCase(Locale.US));
        label.setTextFill(Color.web(MUTED));
        label.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        Label number = new Label(value);
        number.setTextFill(Color.web(TEXT));
        number.setFont(Font.font("Arial", FontWeight.BOLD, 24));
        Label detail = new Label(note);
        detail.setTextFill(Color.web(MUTED));
        detail.setFont(Font.font(10));
        detail.setWrapText(true);
        card.getChildren().addAll(label, number, detail);
        return card;
    }

    private void showRecommendationSummary(HBox summary,
            List<BackendAuthClient.StreamHistoryRecord> tracked,
            BackendAuthClient.ChatActivityResult chatResult,
            BackendAuthClient.FollowerSnapshotResult followerResult) {
        summary.getChildren().clear();
        int totalSamples = tracked.stream().mapToInt(BackendAuthClient.StreamHistoryRecord::viewerSamples).sum();
        long games = tracked.stream().map(BackendAuthClient.StreamHistoryRecord::gameName)
                .filter(v -> v != null && !v.isBlank()).distinct().count();
        int chatMinutes = chatResult != null && chatResult.successful() ? chatResult.records().size() : 0;
        int followerPoints = followerResult != null && followerResult.successful() ? followerResult.snapshots().size() : 0;
        summary.getChildren().addAll(
                recommendationMetric("Tracked streams", String.valueOf(tracked.size()), "Streams with recorded viewer data"),
                recommendationMetric("Viewer samples", String.valueOf(totalSamples), "Collected during live broadcasts"),
                recommendationMetric("Games compared", String.valueOf(games), "Distinct game categories"),
                recommendationMetric("Chat minutes", String.valueOf(chatMinutes), "Minute buckets with message counts"),
                recommendationMetric("Follower snapshots", String.valueOf(followerPoints), "Channel-wide checkpoints"));
    }

    private VBox recommendationCard(String category, String titleText, String evidence,
                                    String action, String limitation) {
        VBox card = new VBox(11);
        card.setPadding(new Insets(19));
        card.setMaxWidth(Double.MAX_VALUE);
        card.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 15; -fx-border-color: #302b40; -fx-border-radius: 15;");
        Label tag = new Label(category.toUpperCase(Locale.US));
        tag.setTextFill(Color.web("#b99aff"));
        tag.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        Label title = new Label(titleText);
        title.setTextFill(Color.web(TEXT));
        title.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        title.setWrapText(true);
        Label evidenceLabel = new Label(evidence);
        evidenceLabel.setTextFill(Color.web("#c0bdce"));
        evidenceLabel.setWrapText(true);
        evidenceLabel.setMaxWidth(900);
        VBox actionBox = new VBox(5);
        actionBox.setPadding(new Insets(12));
        actionBox.setStyle("-fx-background-color: #201a2d; -fx-background-radius: 10; -fx-border-color: #45345e; -fx-border-radius: 10;");
        Label actionTitle = new Label("WHAT TO DO NEXT");
        actionTitle.setTextFill(Color.web("#b99aff"));
        actionTitle.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        Label actionText = new Label(action);
        actionText.setTextFill(Color.web(TEXT));
        actionText.setWrapText(true);
        actionBox.getChildren().addAll(actionTitle, actionText);
        Label caveat = new Label("READ THIS RIGHT: " + limitation);
        caveat.setTextFill(Color.web(MUTED));
        caveat.setFont(Font.font(10));
        caveat.setWrapText(true);
        card.getChildren().addAll(tag, title, evidenceLabel, actionBox, caveat);
        return card;
    }

    private void loadRecommendations(VBox results, Label status, Button refresh, HBox summary) {
        if (sessionToken == null || sessionToken.isBlank()) {
            status.setText("Your session is unavailable. Please sign in again.");
            return;
        }

        refresh.setDisable(true);
        status.setText("Analyzing your recorded Twitch data...");
        results.getChildren().clear();
        summary.getChildren().clear();
        Label loading = new Label("Loading stream performance, chat activity, and follower history...");
        loading.setTextFill(Color.web(MUTED));
        results.getChildren().add(loading);

        Thread worker = new Thread(() -> {
            BackendAuthClient.StreamHistoryResult streamResult =
                    backendAuthClient.getStreamHistory(sessionToken);
            BackendAuthClient.ChatActivityResult chatResult =
                    backendAuthClient.getChatActivity(sessionToken);
            BackendAuthClient.FollowerSnapshotResult followerResult =
                    backendAuthClient.getFollowerSnapshots(sessionToken);

            Platform.runLater(() -> {
                refresh.setDisable(false);
                results.getChildren().clear();

                if (streamResult == null || !streamResult.successful()) {
                    status.setText(streamResult == null
                            ? "Stream history could not be loaded."
                            : streamResult.message());
                    results.getChildren().add(emptyState(
                            "Recommendations are unavailable",
                            "StreamForge could not retrieve your stream history. Refresh the page or check your backend connection."));
                    return;
                }

                List<BackendAuthClient.StreamHistoryRecord> tracked =
                        streamResult.records().stream()
                                .filter(r -> "tracked".equalsIgnoreCase(r.streamSource()))
                                .filter(r -> r.viewerSamples() > 0)
                                .toList();

                showRecommendationSummary(summary, tracked, chatResult, followerResult);

                if (tracked.isEmpty()) {
                    status.setText("Waiting for recorded stream data.");
                    results.getChildren().add(emptyState(
                            "Not enough stream data yet",
                            "Keep StreamForge running while you stream on Twitch. Once it records viewer samples, recommendations about games and stream performance will appear here."));
                    if (followerResult != null && followerResult.successful()) {
                        addFollowerRecommendation(results, followerResult.snapshots());
                    }
                    return;
                }

                int recommendationCount = 0;
                recommendationCount += addGameRecommendation(results, tracked);
                recommendationCount += addBestTimeRecommendation(results, tracked);
                recommendationCount += addChatRecommendation(results, tracked, chatResult);
                recommendationCount += addStreamLengthRecommendation(results, tracked);
                if (followerResult != null && followerResult.successful()) {
                    recommendationCount += addFollowerRecommendation(results, followerResult.snapshots());
                }

                if (recommendationCount == 0) {
                    results.getChildren().add(emptyState(
                            "More data will improve your recommendations",
                            "StreamForge has some stream history, but it needs more comparisons or chat/follower snapshots before it can make useful suggestions."));
                }

                status.setText(recommendationCount + " data-based recommendation(s) generated · "
                        + tracked.size() + " tracked stream(s) analyzed");
            });
        }, "recommendations-loader");

        worker.setDaemon(true);
        worker.start();
    }

    private int addGameRecommendation(
            VBox results,
            List<BackendAuthClient.StreamHistoryRecord> streams) {

        java.util.Map<String, List<BackendAuthClient.StreamHistoryRecord>> byGame =
                streams.stream().collect(java.util.stream.Collectors.groupingBy(
                        r -> safeText(r.gameName(), "Unknown game")));

        List<java.util.Map.Entry<String, List<BackendAuthClient.StreamHistoryRecord>>> ranked =
                byGame.entrySet().stream()
                        .filter(entry -> !entry.getKey().equals("Unknown game"))
                        .sorted((a, b) -> Double.compare(
                                b.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                                        .average().orElse(0),
                                a.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                                        .average().orElse(0)))
                        .toList();

        if (ranked.isEmpty()) return 0;

        var best = ranked.get(0);
        double bestAverage = best.getValue().stream()
                .mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                .average().orElse(0);

        String detail = String.format(Locale.US,
                "%s has your highest recorded average viewer count at %.1f across %d tracked stream(s).",
                best.getKey(), bestAverage, best.getValue().size());

        if (ranked.size() > 1) {
            var second = ranked.get(1);
            double secondAverage = second.getValue().stream()
                    .mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                    .average().orElse(0);
            detail += String.format(Locale.US,
                    " The next game averages %.1f viewers. Consider testing %s again and comparing the results.",
                    secondAverage, best.getKey());
        } else {
            detail += " You only have one game category with recorded data so far, so compare it with another game after a few more streams.";
        }

        results.getChildren().add(recommendationCard("GAME STRATEGY", "Build around the game showing your strongest viewer results", detail,
                "Run a controlled comparison: stream this game in two similar time slots, keep the stream length close, and compare average viewers, peak viewers, chat rate, and follower change after each session.",
                "This is an average from the streams currently recorded, not proof that the game alone caused the result. A small sample can be affected by day, time, title, and promotion."));
        return 1;
    }

    private int addBestTimeRecommendation(
            VBox results,
            List<BackendAuthClient.StreamHistoryRecord> streams) {

        java.util.Map<Integer, List<BackendAuthClient.StreamHistoryRecord>> byHour =
                new java.util.HashMap<>();

        for (BackendAuthClient.StreamHistoryRecord stream : streams) {
            if (stream.startedAt() == null || stream.startedAt().isBlank()) continue;
            try {
                int hour = Instant.parse(stream.startedAt())
                        .atZone(ZoneId.of("America/New_York")).getHour();
                byHour.computeIfAbsent(hour, ignored -> new java.util.ArrayList<>()).add(stream);
            } catch (Exception ignored) {
                // Skip records with an invalid start time rather than guessing.
            }
        }

        var strongestHour = byHour.entrySet().stream()
                .filter(entry -> entry.getValue().size() >= 2)
                .max(java.util.Comparator.comparingDouble(entry ->
                        entry.getValue().stream()
                                .mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                                .average().orElse(0)));

        if (strongestHour.isEmpty()) return 0;

        int hour = strongestHour.get().getKey();
        double averageViewers = strongestHour.get().getValue().stream()
                .mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                .average().orElse(0);
        String timeLabel = java.time.LocalTime.of(hour, 0)
                .format(DateTimeFormatter.ofPattern("h a", Locale.US));
        String nextHourLabel = java.time.LocalTime.of((hour + 1) % 24, 0)
                .format(DateTimeFormatter.ofPattern("h a", Locale.US));

        String detail = String.format(Locale.US,
                "Streams that started between %s and %s Eastern time averaged %.1f viewers across %d tracked streams. Consider testing this start time again and compare it with other time slots. This is an early pattern, not a guarantee of future results.",
                timeLabel, nextHourLabel, averageViewers, strongestHour.get().getValue().size());

        results.getChildren().add(recommendationCard("SCHEDULING", "Test the time window that has performed best so far", detail,
                "Schedule your next two comparable streams around this start time. Then test a different time slot with the same game and a similar duration. Compare the results rather than changing everything at once.",
                "Only start hours with at least two recorded streams are considered. This is an early pattern and does not measure every hour of the stream."));
        return 1;
    }

    private int addChatRecommendation(
            VBox results,
            List<BackendAuthClient.StreamHistoryRecord> streams,
            BackendAuthClient.ChatActivityResult chatResult) {

        if (chatResult == null || !chatResult.successful() || chatResult.records().isEmpty()) {
            results.getChildren().add(recommendationCard("COMMUNITY", "Collect enough chat activity to learn what gets viewers talking",
                    "There are not enough recorded chat messages yet to compare conversation levels across your streams.",
                    "Keep StreamForge running during your next live sessions. After several streams, compare messages per live minute by game and stream format. Look for segments where chat rises alongside viewer counts.",
                    "StreamForge stores message counts by minute, not message text or usernames. It cannot identify the exact topic that caused a chat spike."));
            return 1;
        }

        java.util.Map<String, Integer> messagesByStream = new java.util.HashMap<>();
        for (BackendAuthClient.ChatActivityRecord record : chatResult.records()) {
            if (record.twitchStreamId() != null && !record.twitchStreamId().isBlank()) {
                messagesByStream.merge(record.twitchStreamId(),
                        Math.max(0, record.messageCount()), Integer::sum);
            }
        }

        List<BackendAuthClient.StreamHistoryRecord> withChat = streams.stream()
                .filter(stream -> stream.twitchStreamId() != null
                        && messagesByStream.containsKey(stream.twitchStreamId())
                        && stream.durationSeconds() > 0)
                .toList();

        if (withChat.isEmpty()) {
            results.getChildren().add(recommendationCard("COMMUNITY", "Connect chat activity to more tracked streams",
                    "Chat minute records exist, but they do not currently match the tracked streams being compared.",
                    "Keep the chat collector connected during future streams and refresh this page after the next session. The goal is to compare messages per minute across multiple streams, not just total message counts.",
                    "Unmatched chat records are excluded so StreamForge does not attribute activity to the wrong broadcast."));
            return 1;
        }

        BackendAuthClient.StreamHistoryRecord best = withChat.stream()
                .max(java.util.Comparator.comparingDouble(stream ->
                        messagesByStream.get(stream.twitchStreamId())
                                / (stream.durationSeconds() / 60.0)))
                .orElseThrow();

        double bestRate = messagesByStream.get(best.twitchStreamId())
                / (best.durationSeconds() / 60.0);

        String detail = String.format(Locale.US,
                "Your highest recorded chat rate was %.2f messages per minute during “%s” (%s). Review what you were doing in that stream and consider testing a similar format again.",
                bestRate, safeText(best.streamTitle(), "Untitled stream"),
                safeText(best.gameName(), "Unknown game"));

        results.getChildren().add(recommendationCard("COMMUNITY", "Use your strongest chat session as a format to test", detail,
                "Review the stream VOD and note what was happening during its most active sections. Try one similar segment in your next stream, then compare messages per minute and average viewers.",
                "The current comparison uses total recorded messages divided by stream duration. It does not identify which exact moments or topics created the activity."));
        return 1;
    }

    private int addStreamLengthRecommendation(
            VBox results,
            List<BackendAuthClient.StreamHistoryRecord> streams) {

        if (streams.size() < 2) return 0;

        List<BackendAuthClient.StreamHistoryRecord> valid = streams.stream()
                .filter(r -> r.durationSeconds() > 0)
                .toList();
        if (valid.size() < 2) return 0;

        BackendAuthClient.StreamHistoryRecord best = valid.stream()
                .max(java.util.Comparator.comparingInt(
                        BackendAuthClient.StreamHistoryRecord::averageViewers))
                .orElseThrow();

        long durationMinutes = best.durationSeconds() / 60;
        String durationLabel = durationMinutes >= 60
                ? (durationMinutes / 60) + "h " + (durationMinutes % 60) + "m"
                : durationMinutes + "m";

        String detail = "Your highest-average-viewer tracked stream lasted "
                + durationLabel + " and averaged " + best.averageViewers()
                + " viewers. Use that length as a reference, not a fixed rule; compare a few streams before deciding what duration works best.";

        results.getChildren().add(recommendationCard("STREAM FORMAT", "Use your best-performing stream length as a test point", detail,
                "Try one stream near this length and another that is modestly shorter or longer. Keep the game and start time as consistent as possible, then compare average viewers and chat rate.",
                "One strong stream does not establish an ideal duration. Viewer performance can also depend on game, day, start time, and audience availability."));
        return 1;
    }

    private int addFollowerRecommendation(
            VBox results,
            List<BackendAuthClient.FollowerSnapshotRecord> followerSnapshots) {

        if (followerSnapshots == null || followerSnapshots.size() < 2) return 0;

        List<BackendAuthClient.FollowerSnapshotRecord> snapshots =
                followerSnapshots.stream()
                        .filter(snapshot -> snapshot.capturedAt() != null
                                && !snapshot.capturedAt().isBlank())
                        .sorted(java.util.Comparator.comparing(
                                BackendAuthClient.FollowerSnapshotRecord::capturedAt))
                        .toList();

        if (snapshots.size() < 2) return 0;

        int first = snapshots.get(0).followerCount();
        int latest = snapshots.get(snapshots.size() - 1).followerCount();
        int change = latest - first;
        double percent = first <= 0 ? 0 : change * 100.0 / first;

        String direction = change > 0 ? "increased" : change < 0 ? "decreased" : "has not changed";
        String changeText = change > 0 ? "+" + change : String.valueOf(change);
        String detail = String.format(Locale.US,
                "Your recorded channel follower count %s by %s (%.2f%%) between the first and latest saved snapshots. Keep tracking this trend and compare it with future streaming periods. These snapshots show channel-wide change and do not attribute new followers to a specific stream.",
                direction, changeText, percent);

        results.getChildren().add(recommendationCard("CHANNEL GROWTH", "Measure follower growth across streaming periods", detail,
                "Record follower totals before and after several streaming periods. Compare the change across weeks and note which games, schedules, and content formats were used during each period.",
                "Follower snapshots are channel-wide. StreamForge cannot currently attribute those new followers to one specific stream or game."));
        return 1;
    }

    private void buildClipsPage(VBox content) {
        VBox twitchPanel = analyticsPanel("TWITCH CLIPS", "Clips published on your connected Twitch channel");
        twitchPanel.setMaxWidth(Double.MAX_VALUE);

        Label twitchStatus = new Label("Load clips from your connected Twitch account.");
        twitchStatus.setTextFill(Color.web(MUTED));

        TableView<BackendAuthClient.TwitchClipRecord> clipsTable = new TableView<>();
        clipsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        clipsTable.setPlaceholder(new Label("No Twitch clips loaded yet."));
        clipsTable.setPrefHeight(390);
        clipsTable.setStyle("-fx-background-color: " + CARD + "; -fx-control-inner-background: " + CARD + "; " +
                "-fx-background-radius: 12; -fx-border-color: #292938; -fx-border-radius: 12; " +
                "-fx-table-cell-border-color: #28283a; -fx-selection-bar: #3b3159;");

        TableColumn<BackendAuthClient.TwitchClipRecord, String> clipTitle = new TableColumn<>("Clip");
        clipTitle.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                safeText(data.getValue().title(), "Untitled clip")));
        TableColumn<BackendAuthClient.TwitchClipRecord, String> creator = new TableColumn<>("Created by");
        creator.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                safeText(data.getValue().creatorName(), "Unknown")));
        TableColumn<BackendAuthClient.TwitchClipRecord, String> views = new TableColumn<>("Views");
        views.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                String.format(Locale.US, "%,d", data.getValue().viewCount())));
        TableColumn<BackendAuthClient.TwitchClipRecord, String> duration = new TableColumn<>("Length");
        duration.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                String.format(Locale.US, "%.1f sec", data.getValue().duration())));
        TableColumn<BackendAuthClient.TwitchClipRecord, String> created = new TableColumn<>("Created");
        created.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                formatEasternDate(data.getValue().createdAt())));
        clipsTable.getColumns().addAll(clipTitle, creator, views, duration, created);

        Button refreshClips = primaryButton("↻  Load Twitch Clips");
        refreshClips.setMaxWidth(210);
        Button openClip = secondaryButton("Open Selected Clip");
        openClip.setMaxWidth(190);
        refreshClips.setOnAction(e -> {
            twitchStatus.setText("Loading clips from Twitch...");
            refreshClips.setDisable(true);
            Thread worker = new Thread(() -> {
                BackendAuthClient.TwitchClipsResult result = backendAuthClient.getTwitchClips(sessionToken);
                Platform.runLater(() -> {
                    refreshClips.setDisable(false);
                    twitchStatus.setText(result.message());
                    if (result.successful()) clipsTable.getItems().setAll(result.clips());
                });
            }, "twitch-clips-loader");
            worker.setDaemon(true);
            worker.start();
        });
        openClip.setOnAction(e -> {
            BackendAuthClient.TwitchClipRecord selected = clipsTable.getSelectionModel().getSelectedItem();
            if (selected == null || selected.url() == null || selected.url().isBlank()) {
                twitchStatus.setText("Select a Twitch clip first.");
                return;
            }
            try {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(selected.url()));
            } catch (Exception ex) {
                twitchStatus.setText("Unable to open the selected Twitch clip.");
            }
        });
        HBox twitchActions = new HBox(10, refreshClips, openClip, twitchStatus);
        twitchActions.setAlignment(Pos.CENTER_LEFT);
        twitchPanel.getChildren().addAll(twitchActions, clipsTable);

        VBox uploadsPanel = analyticsPanel("MY UPLOADS", "Keep your own video files together in your StreamForge library");
        uploadsPanel.setMaxWidth(Double.MAX_VALUE);
        Label uploadInfo = new Label("Choose video files from your computer. StreamForge copies them into a local library folder so the originals stay untouched.");
        uploadInfo.setTextFill(Color.web(MUTED));
        uploadInfo.setWrapText(true);

        ListView<String> uploadList = new ListView<>();
        uploadList.setPrefHeight(190);
        uploadList.setPlaceholder(new Label("No videos uploaded yet."));
        uploadList.setStyle("-fx-background-color: " + CARD + "; -fx-control-inner-background: " + CARD + ";");

        Path uploadDirectory = Path.of(System.getProperty("user.home"), "StreamForge", "uploads");
        Runnable reloadUploads = () -> {
            try {
                Files.createDirectories(uploadDirectory);
                List<String> names;
                try (var paths = Files.list(uploadDirectory)) {
                    names = paths.filter(Files::isRegularFile)
                            .map(path -> path.getFileName().toString())
                            .sorted(String.CASE_INSENSITIVE_ORDER)
                            .toList();
                }
                uploadList.getItems().setAll(names);
            } catch (Exception ex) {
                uploadInfo.setText("Could not open the local upload folder: " + ex.getMessage());
            }
        };

        Button addVideos = primaryButton("+  Upload Videos");
        addVideos.setMaxWidth(190);
        Button openUploadFolder = secondaryButton("Open Upload Folder");
        openUploadFolder.setMaxWidth(190);
        Label uploadStatus = new Label("Files are stored locally on this computer.");
        uploadStatus.setTextFill(Color.web(MUTED));
        addVideos.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Choose videos for StreamForge");
            chooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Video files", "*.mp4", "*.mov", "*.m4v", "*.webm", "*.mkv", "*.avi"),
                    new FileChooser.ExtensionFilter("All files", "*.*")
            );
            List<File> selectedFiles = chooser.showOpenMultipleDialog(primaryStage);
            if (selectedFiles == null || selectedFiles.isEmpty()) return;
            int copied = 0;
            try {
                Files.createDirectories(uploadDirectory);
                for (File selected : selectedFiles) {
                    String originalName = selected.getName().replaceAll("[^A-Za-z0-9._ -]", "_");
                    String storedName = java.util.UUID.randomUUID().toString().substring(0, 8) + "_" + originalName;
                    Files.copy(selected.toPath(), uploadDirectory.resolve(storedName), StandardCopyOption.COPY_ATTRIBUTES);
                    copied++;
                }
                uploadStatus.setText("Added " + copied + " video file(s) to your local library.");
                reloadUploads.run();
            } catch (Exception ex) {
                uploadStatus.setText("Upload stopped: " + ex.getMessage());
            }
        });
        openUploadFolder.setOnAction(e -> {
            try {
                Files.createDirectories(uploadDirectory);
                java.awt.Desktop.getDesktop().open(uploadDirectory.toFile());
            } catch (Exception ex) {
                uploadStatus.setText("Unable to open the upload folder.");
            }
        });
        HBox uploadActions = new HBox(10, addVideos, openUploadFolder, uploadStatus);
        uploadActions.setAlignment(Pos.CENTER_LEFT);
        uploadsPanel.getChildren().addAll(uploadInfo, uploadActions, uploadList);

        Label limitation = new Label("Note: uploaded videos are currently stored locally. Automatic video analysis and cloud syncing are separate features we can add after the clip library is working.");
        limitation.setTextFill(Color.web("#e5b45c"));
        limitation.setWrapText(true);
        content.getChildren().addAll(twitchPanel, uploadsPanel, limitation);
        reloadUploads.run();
    }

    private void buildSchedulePage(VBox content) {
        VBox schedulePanel = analyticsPanel("PLAN YOUR STREAMS",
                "Add upcoming sessions and keep your streaming routine organized");
        schedulePanel.setMaxWidth(Double.MAX_VALUE);

        Label intro = new Label("Create a plan for your next broadcast. Your schedule is saved on this computer and will still be here when you reopen StreamForge.");
        intro.setTextFill(Color.web(MUTED));
        intro.setWrapText(true);

        DatePicker datePicker = new DatePicker(java.time.LocalDate.now());
        datePicker.setPrefWidth(170);
        TextField timeField = new TextField("19:00");
        timeField.setPromptText("HH:mm (24-hour)");
        timeField.setPrefWidth(135);
        TextField titleField = new TextField();
        titleField.setPromptText("Example: Ranked with viewers");
        titleField.setPrefWidth(260);
        TextField gameField = new TextField();
        gameField.setPromptText("Game or category");
        gameField.setPrefWidth(210);
        TextField notesField = new TextField();
        notesField.setPromptText("Optional notes or goals");
        notesField.setPrefWidth(300);
        for (TextField field : List.of(timeField, titleField, gameField, notesField)) styleInput(field);

        Label status = new Label("Your planned sessions will appear below.");
        status.setTextFill(Color.web(MUTED));
        Label formHeading = new Label("Add a streaming session");
        formHeading.setTextFill(Color.web(TEXT));
        formHeading.setFont(Font.font("Arial", FontWeight.BOLD, 16));

        TableView<ScheduleEntry> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(360);
        table.setPlaceholder(new Label("No sessions planned yet. Add your first stream above."));
        table.setStyle("-fx-background-color: " + CARD + "; -fx-control-inner-background: " + CARD + "; " +
                "-fx-background-radius: 12; -fx-border-color: #292938; -fx-border-radius: 12; " +
                "-fx-table-cell-border-color: #28283a; -fx-selection-bar: #3b3159;");

        TableColumn<ScheduleEntry, String> dateColumn = new TableColumn<>("Date");
        dateColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().dateTime().format(DateTimeFormatter.ofPattern("M/d/yyyy"))));
        TableColumn<ScheduleEntry, String> timeColumn = new TableColumn<>("Time");
        timeColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().dateTime().format(DateTimeFormatter.ofPattern("h:mm a"))));
        TableColumn<ScheduleEntry, String> titleColumn = new TableColumn<>("Stream title");
        titleColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().title()));
        TableColumn<ScheduleEntry, String> gameColumn = new TableColumn<>("Game / category");
        gameColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().game()));
        TableColumn<ScheduleEntry, String> notesColumn = new TableColumn<>("Notes");
        notesColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().notes()));
        table.getColumns().addAll(dateColumn, timeColumn, titleColumn, gameColumn, notesColumn);

        List<ScheduleEntry> entries = loadScheduleEntries();
        javafx.collections.ObservableList<ScheduleEntry> rows = javafx.collections.FXCollections.observableArrayList();
        rows.setAll(entries);
        sortScheduleRows(rows);
        table.setItems(rows);

        final ScheduleEntry[] editing = {null};
        Button saveButton = primaryButton("+  Add to Schedule");
        saveButton.setMaxWidth(190);
        Button clearButton = secondaryButton("Clear Form");
        clearButton.setMaxWidth(130);
        Button editButton = secondaryButton("Edit Selected");
        editButton.setMaxWidth(140);
        Button deleteButton = secondaryButton("Delete Selected");
        deleteButton.setMaxWidth(150);

        Runnable clearForm = () -> {
            editing[0] = null;
            datePicker.setValue(java.time.LocalDate.now());
            timeField.setText("19:00");
            titleField.clear();
            gameField.clear();
            notesField.clear();
            saveButton.setText("+  Add to Schedule");
            formHeading.setText("Add a streaming session");
        };

        saveButton.setOnAction(e -> {
            String title = titleField.getText() == null ? "" : titleField.getText().trim();
            String game = gameField.getText() == null ? "" : gameField.getText().trim();
            String notes = notesField.getText() == null ? "" : notesField.getText().trim();
            if (datePicker.getValue() == null || title.isBlank() || game.isBlank()) {
                status.setText("Choose a date and enter a stream title and game/category.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            java.time.LocalTime parsedTime;
            try {
                parsedTime = java.time.LocalTime.parse(timeField.getText().trim(), DateTimeFormatter.ofPattern("H:mm"));
            } catch (Exception ex) {
                status.setText("Enter a valid time in 24-hour format, such as 19:30.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            java.time.LocalDateTime dateTime = java.time.LocalDateTime.of(datePicker.getValue(), parsedTime);
            ScheduleEntry updated = new ScheduleEntry(
                    editing[0] == null ? java.util.UUID.randomUUID().toString() : editing[0].id(),
                    dateTime, title, game, notes);
            if (editing[0] == null) rows.add(updated);
            else {
                int index = rows.indexOf(editing[0]);
                if (index >= 0) rows.set(index, updated);
            }
            sortScheduleRows(rows);
            if (saveScheduleEntries(rows)) {
                status.setText(editing[0] == null ? "Stream session added to your schedule." : "Stream session updated.");
                status.setTextFill(Color.web("#8ee6bd"));
                clearForm.run();
            } else {
                status.setText("Could not save your schedule. Check that StreamForge can write to your user folder.");
                status.setTextFill(Color.web("#ff8585"));
            }
        });

        clearButton.setOnAction(e -> {
            clearForm.run();
            status.setText("Form cleared.");
            status.setTextFill(Color.web(MUTED));
        });
        editButton.setOnAction(e -> {
            ScheduleEntry selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                status.setText("Select a session in the table before editing it.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            editing[0] = selected;
            datePicker.setValue(selected.dateTime().toLocalDate());
            timeField.setText(selected.dateTime().format(DateTimeFormatter.ofPattern("HH:mm")));
            titleField.setText(selected.title());
            gameField.setText(selected.game());
            notesField.setText(selected.notes());
            saveButton.setText("Save Changes");
            formHeading.setText("Edit streaming session");
            status.setText("Update the details, then choose Save Changes.");
            status.setTextFill(Color.web(MUTED));
        });
        deleteButton.setOnAction(e -> {
            ScheduleEntry selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                status.setText("Select a session in the table before deleting it.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            rows.remove(selected);
            if (saveScheduleEntries(rows)) {
                if (editing[0] == selected) clearForm.run();
                status.setText("Selected session deleted.");
                status.setTextFill(Color.web("#8ee6bd"));
            } else {
                rows.add(selected);
                sortScheduleRows(rows);
                status.setText("Could not save the change. The session was kept in the list.");
                status.setTextFill(Color.web("#ff8585"));
            }
        });

        HBox firstRow = new HBox(10, datePicker, timeField, titleField);
        firstRow.setAlignment(Pos.CENTER_LEFT);
        HBox secondRow = new HBox(10, gameField, notesField);
        secondRow.setAlignment(Pos.CENTER_LEFT);
        HBox formActions = new HBox(10, saveButton, clearButton, status);
        formActions.setAlignment(Pos.CENTER_LEFT);
        HBox tableActions = new HBox(10, editButton, deleteButton);
        tableActions.setAlignment(Pos.CENTER_LEFT);

        schedulePanel.getChildren().addAll(formHeading, intro, firstRow, secondRow, formActions,
                new Label("Your planned sessions"), tableActions, table);
        content.getChildren().add(schedulePanel);
    }

    private record ScheduleEntry(String id, java.time.LocalDateTime dateTime,
                                 String title, String game, String notes) { }

    private Path scheduleFilePath() {
        return Path.of(System.getProperty("user.home"), "StreamForge", "schedule.txt");
    }

    private List<ScheduleEntry> loadScheduleEntries() {
        Path file = scheduleFilePath();
        if (!Files.exists(file)) return new java.util.ArrayList<>();
        List<ScheduleEntry> entries = new java.util.ArrayList<>();
        try {
            for (String line : Files.readAllLines(file, java.nio.charset.StandardCharsets.UTF_8)) {
                String[] parts = line.split("\\t", -1);
                if (parts.length != 5) continue;
                entries.add(new ScheduleEntry(parts[0], java.time.LocalDateTime.parse(parts[1]),
                        decodeScheduleText(parts[2]), decodeScheduleText(parts[3]), decodeScheduleText(parts[4])));
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        return entries;
    }

    private boolean saveScheduleEntries(List<ScheduleEntry> entries) {
        Path file = scheduleFilePath();
        try {
            Files.createDirectories(file.getParent());
            List<String> lines = entries.stream().map(entry -> entry.id() + "\t"
                    + entry.dateTime() + "\t" + encodeScheduleText(entry.title()) + "\t"
                    + encodeScheduleText(entry.game()) + "\t" + encodeScheduleText(entry.notes())).toList();
            Files.write(file, lines, java.nio.charset.StandardCharsets.UTF_8);
            return true;
        } catch (Exception ex) {
            ex.printStackTrace();
            return false;
        }
    }

    private String encodeScheduleText(String value) {
        return java.util.Base64.getEncoder().encodeToString(
                value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private String decodeScheduleText(String value) {
        try {
            return new String(java.util.Base64.getDecoder().decode(value), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return "";
        }
    }

    private void sortScheduleRows(List<ScheduleEntry> entries) {
        entries.sort(java.util.Comparator.comparing(ScheduleEntry::dateTime));
    }

    // --------------------------- STREAM GOALS ---------------------------

    private void buildGoalsPage(VBox content) {
        VBox panel = analyticsPanel("CREATOR PROGRESS", "Your streaming goals");
        Label intro = new Label("Turn your channel targets into a clear plan. StreamForge checks your saved Twitch data and shows how close you are to each milestone.");
        intro.setTextFill(Color.web(MUTED));
        intro.setWrapText(true);
        intro.setMaxWidth(900);

        javafx.collections.ObservableList<GoalEntry> rows = javafx.collections.FXCollections.observableArrayList(loadGoalEntries());

        Label totalValue = new Label("0");
        Label completedValue = new Label("0");
        Label activeValue = new Label("0");
        Label totalCaption = new Label("Saved goals");
        Label completedCaption = new Label("Targets reached");
        Label activeCaption = new Label("In progress");
        for (Label label : List.of(totalValue, completedValue, activeValue)) {
            label.setTextFill(Color.web(TEXT));
            label.setFont(Font.font("Arial", FontWeight.BOLD, 25));
        }
        for (Label label : List.of(totalCaption, completedCaption, activeCaption)) label.setTextFill(Color.web(MUTED));
        HBox summary = new HBox(12,
                goalSummaryCard("GOAL OVERVIEW", totalValue, totalCaption, "#9561ff"),
                goalSummaryCard("MILESTONES", completedValue, completedCaption, "#75d6ad"),
                goalSummaryCard("NEXT TARGETS", activeValue, activeCaption, "#67b8ff"));
        summary.setFillHeight(true);
        for (javafx.scene.Node node : summary.getChildren()) HBox.setHgrow(node, Priority.ALWAYS);

        VBox createCard = new VBox(12);
        createCard.setPadding(new Insets(18));
        createCard.setStyle("-fx-background-color: #191925; -fx-background-radius: 13; -fx-border-color: #343044; -fx-border-radius: 13;");
        Label createEyebrow = new Label("BUILD YOUR NEXT MILESTONE");
        createEyebrow.setTextFill(Color.web(PURPLE));
        createEyebrow.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        Label createTitle = new Label("Add a creator goal");
        createTitle.setTextFill(Color.web(TEXT));
        createTitle.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        Label createHint = new Label("Choose one metric and set a target you can work toward.");
        createHint.setTextFill(Color.web(MUTED));
        createHint.setWrapText(true);

        ComboBox<String> typeField = new ComboBox<>();
        typeField.getItems().addAll("Followers", "Average viewers", "Chat messages per minute", "Streams this week");
        typeField.setPromptText("Choose a goal metric");
        typeField.setPrefWidth(260);
        typeField.setMaxWidth(Double.MAX_VALUE);
        styleComboBox(typeField);
        TextField targetField = new TextField();
        targetField.setPromptText("Target number");
        styleInput(targetField);
        targetField.setPrefWidth(170);
        targetField.setMaxWidth(Double.MAX_VALUE);
        Button addButton = primaryButton("＋  Add Goal");
        HBox form = new HBox(10, typeField, targetField, addButton);
        form.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(typeField, Priority.ALWAYS);
        createCard.getChildren().addAll(createEyebrow, createTitle, createHint, form);

        Label status = new Label("Your progress is based on recorded Twitch activity.");
        status.setTextFill(Color.web(MUTED));
        status.setWrapText(true);
        Button refreshButton = secondaryButton("↻  Refresh Progress");
        Button deleteButton = secondaryButton("Delete Selected");
        HBox actionBar = new HBox(10, refreshButton, deleteButton, status);
        actionBar.setAlignment(Pos.CENTER_LEFT);
        actionBar.setPadding(new Insets(2, 0, 2, 0));
        HBox.setHgrow(status, Priority.ALWAYS);

        TableView<GoalEntry> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No goals yet — add your first milestone above."));
        table.setFixedCellSize(66);
        table.setPrefHeight(330);
        table.setMinHeight(220);
        table.setItems(rows);
        table.setStyle("-fx-background-color: " + CARD + "; -fx-control-inner-background: " + CARD + "; -fx-background-radius: 12; -fx-border-color: #292938; -fx-border-radius: 12; -fx-table-cell-border-color: #282837;");

        TableColumn<GoalEntry, String> goalColumn = new TableColumn<>("GOAL METRIC");
        goalColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().type()));
        goalColumn.setMinWidth(190);
        goalColumn.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) { setText(null); setGraphic(null); }
                else {
                    Label name = new Label(value);
                    name.setTextFill(Color.web(TEXT));
                    name.setFont(Font.font("Arial", FontWeight.BOLD, 13));
                    setText(null); setGraphic(name);
                }
            }
        });

        TableColumn<GoalEntry, String> targetColumn = new TableColumn<>("TARGET");
        targetColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(formatGoalNumber(data.getValue().target(), data.getValue().type())));
        targetColumn.setMinWidth(100);
        TableColumn<GoalEntry, String> currentColumn = new TableColumn<>("CURRENT");
        currentColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().currentText()));
        currentColumn.setMinWidth(110);

        TableColumn<GoalEntry, String> progressColumn = new TableColumn<>("PROGRESS TO TARGET");
        progressColumn.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().progressText()));
        progressColumn.setMinWidth(220);
        progressColumn.setCellFactory(col -> new TableCell<>() {
            private final ProgressBar bar = new ProgressBar(0);
            private final Label percent = new Label("—");
            private final HBox cell = new HBox(10, bar, percent);
            {
                bar.setPrefWidth(150);
                bar.setMinWidth(90);
                bar.setMaxWidth(Double.MAX_VALUE);
                bar.setStyle("-fx-accent: #9561ff;");
                percent.setTextFill(Color.web(TEXT));
                percent.setFont(Font.font("Arial", FontWeight.BOLD, 12));
                cell.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(bar, Priority.ALWAYS);
            }
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null || value.isBlank() || value.equals("—") || value.equals("Waiting for data")) {
                    setGraphic(null);
                    setText(empty ? null : "Waiting for data");
                    if (!empty) setStyle("-fx-text-fill: " + MUTED + ";");
                } else {
                    try {
                        double amount = Double.parseDouble(value.replace("%", ""));
                        bar.setProgress(Math.max(0, Math.min(1, amount / 100.0)));
                        percent.setText(value);
                        setText(null);
                        setGraphic(cell);
                        setStyle("");
                    } catch (Exception ex) {
                        setGraphic(null);
                        setText(value);
                    }
                }
            }
        });
        table.getColumns().addAll(goalColumn, targetColumn, currentColumn, progressColumn);

        Runnable updateSummary = () -> {
            int reached = 0;
            int active = 0;
            for (GoalEntry goal : rows) {
                String value = goal.progressText();
                if (value != null && value.endsWith("%")) {
                    try { if (Double.parseDouble(value.replace("%", "")) >= 100) reached++; else active++; }
                    catch (Exception ignored) { active++; }
                } else active++;
            }
            totalValue.setText(String.valueOf(rows.size()));
            completedValue.setText(String.valueOf(reached));
            activeValue.setText(String.valueOf(active));
        };
        rows.addListener((javafx.collections.ListChangeListener<GoalEntry>) change -> updateSummary.run());
        updateSummary.run();

        addButton.setOnAction(e -> {
            String type = typeField.getValue();
            if (type == null || type.isBlank()) {
                status.setText("Choose the type of goal first.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            double target;
            try {
                target = Double.parseDouble(targetField.getText().trim());
                if (!Double.isFinite(target) || target <= 0) throw new NumberFormatException();
            } catch (Exception ex) {
                status.setText("Enter a target number greater than zero.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            if (rows.stream().anyMatch(g -> g.type().equals(type))) {
                status.setText("You already have a goal for this metric. Delete it first to change the target.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            rows.add(new GoalEntry(java.util.UUID.randomUUID().toString(), type, target, "Not refreshed", "—"));
            if (saveGoalEntries(rows)) {
                typeField.setValue(null);
                targetField.clear();
                status.setText("Goal saved. Refresh to load your latest progress.");
                status.setTextFill(Color.web("#8ee6bd"));
            } else {
                rows.remove(rows.size() - 1);
                status.setText("Could not save the goal. Check your StreamForge user folder permissions.");
                status.setTextFill(Color.web("#ff8585"));
            }
        });
        deleteButton.setOnAction(e -> {
            GoalEntry selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                status.setText("Select a goal in the table before deleting it.");
                status.setTextFill(Color.web("#ff8585"));
                return;
            }
            rows.remove(selected);
            if (saveGoalEntries(rows)) {
                status.setText("Selected goal deleted.");
                status.setTextFill(Color.web("#8ee6bd"));
            } else {
                rows.add(selected);
                status.setText("Could not save the change. The goal was kept.");
                status.setTextFill(Color.web("#ff8585"));
            }
        });
        refreshButton.setOnAction(e -> refreshGoalProgress(rows, status, refreshButton));

        VBox tableCard = new VBox(12);
        tableCard.setPadding(new Insets(18));
        tableCard.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 14; -fx-border-color: #292938; -fx-border-radius: 14;");
        Label tableEyebrow = new Label("YOUR GOAL TRACKER");
        tableEyebrow.setTextFill(Color.web(PURPLE));
        tableEyebrow.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        Label tableTitle = new Label("Milestones and progress");
        tableTitle.setTextFill(Color.web(TEXT));
        tableTitle.setFont(Font.font("Arial", FontWeight.BOLD, 17));
        Label tableHint = new Label("Select a row to remove a goal. Refresh progress to compare targets with your latest saved Twitch metrics.");
        tableHint.setTextFill(Color.web(MUTED));
        tableHint.setWrapText(true);
        tableCard.getChildren().addAll(tableEyebrow, tableTitle, tableHint, actionBar, table);

        VBox explanation = infoCard("How your progress is calculated",
                "Followers use your latest saved Twitch follower snapshot. Average viewers uses tracked streams with viewer samples. Chat messages per minute uses recorded chat-minute buckets. Streams this week counts tracked streams that started in the last seven days. Imported VODs are not counted as tracked streams.");
        explanation.setMaxWidth(Double.MAX_VALUE);
        panel.getChildren().addAll(intro, summary, createCard, tableCard, explanation);
        content.getChildren().add(panel);
        if (!rows.isEmpty()) refreshGoalProgress(rows, status, refreshButton);
    }

    private VBox goalSummaryCard(String eyebrow, Label value, Label caption, String accent) {
        VBox card = new VBox(8);
        card.setPadding(new Insets(16));
        card.setMinHeight(104);
        card.setStyle("-fx-background-color: #191925; -fx-background-radius: 12; -fx-border-color: #302d40; -fx-border-radius: 12; -fx-border-width: 1 1 1 3; -fx-border-insets: 0; -fx-border-color: " + accent + ";");
        Label top = new Label(eyebrow);
        top.setTextFill(Color.web(MUTED));
        top.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        card.getChildren().addAll(top, value, caption);
        return card;
    }

    private void refreshGoalProgress(javafx.collections.ObservableList<GoalEntry> rows, Label status, Button refreshButton) {
        if (sessionToken == null || sessionToken.isBlank()) {
            status.setText("Your session is unavailable. Please sign in again.");
            status.setTextFill(Color.web("#ff8585"));
            return;
        }
        refreshButton.setDisable(true);
        status.setText("Loading your latest Twitch metrics...");
        Thread worker = new Thread(() -> {
            BackendAuthClient.StreamHistoryResult streams = backendAuthClient.getStreamHistory(sessionToken);
            BackendAuthClient.FollowerSnapshotResult followers = backendAuthClient.getFollowerSnapshots(sessionToken);
            BackendAuthClient.ChatActivityResult chats = backendAuthClient.getChatActivity(sessionToken);
            Platform.runLater(() -> {
                refreshButton.setDisable(false);
                if (streams == null || !streams.successful()) {
                    status.setText("Could not load stream history. Check your backend connection and try again.");
                    status.setTextFill(Color.web("#ff8585"));
                    return;
                }
                List<BackendAuthClient.StreamHistoryRecord> tracked = streams.records().stream()
                        .filter(r -> "tracked".equalsIgnoreCase(r.streamSource()))
                        .filter(r -> r.viewerSamples() > 0).toList();
                double averageViewers = tracked.stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers)
                        .average().orElse(0);
                long streamsThisWeek = tracked.stream().filter(r -> {
                    Instant started = parseGoalInstant(r.startedAt());
                    return started != null && !started.isBefore(Instant.now().minus(7, java.time.temporal.ChronoUnit.DAYS));
                }).count();
                double chatPerMinute = chats != null && chats.successful() && !chats.records().isEmpty()
                        ? chats.records().stream().mapToInt(BackendAuthClient.ChatActivityRecord::messageCount).average().orElse(0) : -1;
                int followerCount = -1;
                if (followers != null && followers.successful() && !followers.snapshots().isEmpty()) {
                    followerCount = followers.snapshots().stream()
                            .max(java.util.Comparator.comparing(BackendAuthClient.FollowerSnapshotRecord::capturedAt))
                            .map(BackendAuthClient.FollowerSnapshotRecord::followerCount).orElse(-1);
                }
                for (int i = 0; i < rows.size(); i++) {
                    GoalEntry goal = rows.get(i);
                    double current;
                    boolean available = true;
                    switch (goal.type()) {
                        case "Followers" -> { current = followerCount; available = followerCount >= 0; }
                        case "Average viewers" -> { current = averageViewers; available = !tracked.isEmpty(); }
                        case "Chat messages per minute" -> { current = chatPerMinute; available = chatPerMinute >= 0; }
                        case "Streams this week" -> { current = streamsThisWeek; available = true; }
                        default -> { current = 0; available = false; }
                    }
                    String currentText = available ? formatGoalNumber(current, goal.type()) : "No data yet";
                    String progressText = available ? String.format(Locale.US, "%.0f%%", Math.min(100, current / goal.target() * 100)) : "Waiting for data";
                    rows.set(i, new GoalEntry(goal.id(), goal.type(), goal.target(), currentText, progressText));
                }
                saveGoalEntries(rows);
                status.setText("Progress updated from your recorded Twitch data.");
                status.setTextFill(Color.web("#8ee6bd"));
            });
        });
        worker.setDaemon(true);
        worker.start();
    }

    private String formatGoalNumber(double value, String type) {
        if (type.equals("Average viewers") || type.equals("Chat messages per minute"))
            return String.format(Locale.US, "%.1f", value);
        return String.format(Locale.US, "%.0f", value);
    }

    private Instant parseGoalInstant(String value) {
        if (value == null || value.isBlank()) return null;
        try { return Instant.parse(value); } catch (Exception ignored) { }
        try { return java.time.OffsetDateTime.parse(value).toInstant(); } catch (Exception ignored) { }
        try { return java.time.LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).toInstant(); } catch (Exception ignored) { }
        return null;
    }

    private record GoalEntry(String id, String type, double target, String currentText, String progressText) { }

    private Path goalFilePath() {
        return Path.of(System.getProperty("user.home"), "StreamForge", "goals.txt");
    }

    private List<GoalEntry> loadGoalEntries() {
        List<GoalEntry> goals = new java.util.ArrayList<>();
        Path file = goalFilePath();
        if (!Files.exists(file)) return goals;
        try {
            for (String line : Files.readAllLines(file, java.nio.charset.StandardCharsets.UTF_8)) {
                String[] parts = line.split("\\t", -1);
                if (parts.length != 5) continue;
                try { goals.add(new GoalEntry(parts[0], decodeScheduleText(parts[1]), Double.parseDouble(parts[2]),
                        decodeScheduleText(parts[3]), decodeScheduleText(parts[4]))); }
                catch (Exception ignored) { }
            }
        } catch (Exception ex) { ex.printStackTrace(); }
        return goals;
    }

    private boolean saveGoalEntries(List<GoalEntry> goals) {
        try {
            Path file = goalFilePath();
            Files.createDirectories(file.getParent());
            List<String> lines = goals.stream().map(g -> g.id() + "\t" + encodeScheduleText(g.type()) + "\t"
                    + g.target() + "\t" + encodeScheduleText(g.currentText()) + "\t"
                    + encodeScheduleText(g.progressText())).toList();
            Files.write(file, lines, java.nio.charset.StandardCharsets.UTF_8);
            return true;
        } catch (Exception ex) { ex.printStackTrace(); return false; }
    }

    private void buildSettingsPage(VBox content, User user) {
        // ACCOUNT INFORMATION
        VBox accountCard = new VBox(12);
        accountCard.setPadding(new Insets(22));
        accountCard.setMaxWidth(650);
        accountCard.setStyle(
                "-fx-background-color: " + CARD + ";" +
                "-fx-background-radius: 14; -fx-border-color: #292938;" +
                "-fx-border-radius: 14;"
        );

        Label accountHeading = new Label("Account information");
        accountHeading.setTextFill(Color.web(TEXT));
        accountHeading.setFont(Font.font("Arial", FontWeight.BOLD, 17));

        Label username = new Label("Username:  " + user.getUsername());
        username.setTextFill(Color.web(MUTED));
        Label email = new Label("Email:  " + user.getEmail());
        email.setTextFill(Color.web(MUTED));
        Label accountId = new Label("Account ID:  " + user.getId());
        accountId.setTextFill(Color.web(MUTED));

        accountCard.getChildren().addAll(accountHeading, username, email, accountId);

        // TWITCH ACCOUNT
        VBox twitchCard = new VBox(14);
        twitchCard.setPadding(new Insets(22));
        twitchCard.setMaxWidth(650);
        twitchCard.setStyle(
                "-fx-background-color: " + CARD + ";" +
                "-fx-background-radius: 14; -fx-border-color: #292938;" +
                "-fx-border-radius: 14;"
        );

        Label twitchHeading = new Label("Twitch account");
        twitchHeading.setTextFill(Color.web(TEXT));
        twitchHeading.setFont(Font.font("Arial", FontWeight.BOLD, 17));

        Label twitchDescription = new Label(
                "Connect your Twitch account to prepare StreamForge for creator data."
        );
        twitchDescription.setTextFill(Color.web(MUTED));
        twitchDescription.setWrapText(true);

        Label twitchStatus = new Label("Checking Twitch connection...");
        twitchStatus.setTextFill(Color.web(MUTED));

        Label twitchUsername = new Label("");
        twitchUsername.setTextFill(Color.web(TEXT));

        VBox twitchProfileBox = new VBox(10);
        twitchProfileBox.setPadding(new Insets(12));
        twitchProfileBox.setStyle("-fx-background-color: #191923; -fx-background-radius: 10;");
        twitchProfileBox.setVisible(false);
        twitchProfileBox.setManaged(false);

        ImageView twitchProfileImage = new ImageView();
        twitchProfileImage.setFitWidth(86);
        twitchProfileImage.setFitHeight(86);
        twitchProfileImage.setPreserveRatio(true);
        twitchProfileImage.setStyle("-fx-background-radius: 50;");

        Label profileDisplayName = new Label();
        profileDisplayName.setTextFill(Color.web(TEXT));
        profileDisplayName.setFont(Font.font("Arial", FontWeight.BOLD, 18));

        Label profileUsername = new Label();
        profileUsername.setTextFill(Color.web(MUTED));

        Label profileUserId = new Label();
        profileUserId.setTextFill(Color.web(MUTED));
        profileUserId.setWrapText(true);

        Label profileDescription = new Label();
        profileDescription.setTextFill(Color.web(MUTED));
        profileDescription.setWrapText(true);

        Hyperlink profileLink = new Hyperlink("Open Twitch profile");
        profileLink.setStyle("-fx-text-fill: #aa86ff;");

        HBox profileHeader = new HBox(14, twitchProfileImage,
                new VBox(6, profileDisplayName, profileUsername, profileUserId));
        profileHeader.setAlignment(Pos.CENTER_LEFT);
        twitchProfileBox.getChildren().addAll(profileHeader, profileDescription, profileLink);

        Button connectButton = primaryButton("Connect Twitch");
        connectButton.setMaxWidth(220);

        Button refreshButton = secondaryButton("Refresh Status");
        refreshButton.setMaxWidth(220);

        Button disconnectButton = secondaryButton("Disconnect Twitch");
        disconnectButton.setMaxWidth(220);
        disconnectButton.setVisible(false);
        disconnectButton.setManaged(false);

        Label twitchFeedback = new Label("");
        twitchFeedback.setWrapText(true);
        twitchFeedback.setTextFill(Color.web(MUTED));

        connectButton.setOnAction(e -> {
            if (sessionToken == null) {
                twitchFeedback.setText("Your session has expired. Please sign in again.");
                return;
            }

            connectButton.setDisable(true);
            twitchFeedback.setText("Opening Twitch authorization in your browser...");

            Thread worker = new Thread(() -> {
                BackendAuthClient.TwitchActionResult result =
                        backendAuthClient.connectTwitch(sessionToken);

                Platform.runLater(() -> {
                    connectButton.setDisable(false);
                    twitchFeedback.setText(result.message());
                    if (result.successful()) {
                        twitchStatus.setText(
                                "Finish authorization in your browser, then select Refresh Status."
                        );
                    }
                });
            });
            worker.setDaemon(true);
            worker.start();
        });

        refreshButton.setOnAction(e -> refreshTwitchStatus(
                twitchStatus, twitchUsername, twitchFeedback,
                connectButton, disconnectButton, refreshButton,
                twitchProfileBox, twitchProfileImage, profileDisplayName,
                profileUsername, profileUserId, profileDescription, profileLink
        ));

        disconnectButton.setOnAction(e -> {
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
            confirmation.setTitle("Disconnect Twitch");
            confirmation.setHeaderText("Disconnect your Twitch account?");
            confirmation.setContentText(
                    "This removes the Twitch account linked to your StreamForge profile."
            );

            confirmation.showAndWait().ifPresent(response -> {
                if (response == ButtonType.OK) {
                    disconnectButton.setDisable(true);
                    twitchFeedback.setText("Disconnecting Twitch...");

                    Thread worker = new Thread(() -> {
                        BackendAuthClient.TwitchActionResult result =
                                backendAuthClient.disconnectTwitch(sessionToken);

                        Platform.runLater(() -> {
                            disconnectButton.setDisable(false);
                            twitchFeedback.setText(result.message());
                            refreshTwitchStatus(
                                    twitchStatus, twitchUsername, twitchFeedback,
                                    connectButton, disconnectButton, refreshButton,
                                    twitchProfileBox, twitchProfileImage, profileDisplayName,
                                    profileUsername, profileUserId, profileDescription, profileLink
                            );
                        });
                    });
                    worker.setDaemon(true);
                    worker.start();
                }
            });
        });

        twitchCard.getChildren().addAll(
                twitchHeading, twitchDescription, twitchStatus, twitchUsername,
                twitchProfileBox, connectButton, refreshButton, disconnectButton, twitchFeedback
        );

        // SIGN OUT
        Button signOutButton = secondaryButton("Sign out of StreamForge");
        signOutButton.setMaxWidth(260);
        signOutButton.setOnAction(e -> {
            if (sessionToken != null) {
                backendAuthClient.logout(sessionToken);
                sessionToken = null;
            }
            currentUser = null;
            showLoginScreen(null);
        });

        content.getChildren().addAll(accountCard, twitchCard, signOutButton);

        // Load the current Twitch connection status when Settings opens.
        refreshTwitchStatus(
                twitchStatus, twitchUsername, twitchFeedback,
                connectButton, disconnectButton, refreshButton,
                twitchProfileBox, twitchProfileImage, profileDisplayName,
                profileUsername, profileUserId, profileDescription, profileLink
        );
    }

    private void refreshTwitchStatus(
            Label status,
            Label username,
            Label feedback,
            Button connectButton,
            Button disconnectButton,
            Button refreshButton,
            VBox profileBox,
            ImageView profileImage,
            Label profileDisplayName,
            Label profileUsername,
            Label profileUserId,
            Label profileDescription,
            Hyperlink profileLink
    ) {
        if (sessionToken == null) {
            status.setText("You are not signed in.");
            return;
        }

        refreshButton.setDisable(true);
        status.setText("Checking Twitch connection...");

        Thread worker = new Thread(() -> {
            BackendAuthClient.TwitchStatusResult result =
                    backendAuthClient.getTwitchStatus(sessionToken);

            Platform.runLater(() -> {
                refreshButton.setDisable(false);

                if (!result.successful()) {
                    status.setText("Unable to check Twitch connection.");
                    status.setTextFill(Color.web(MUTED));
                    username.setText("");
                    profileBox.setVisible(false);
                    profileBox.setManaged(false);
                    feedback.setText(result.message());
                    connectButton.setVisible(true);
                    connectButton.setManaged(true);
                    disconnectButton.setVisible(false);
                    disconnectButton.setManaged(false);
                    return;
                }

                if (result.connected()) {
                    status.setText("Twitch connected");
                    status.setTextFill(Color.web("#36d6a0"));

                    String displayName = result.displayName();
                    if (displayName == null || displayName.isBlank()) {
                        displayName = result.username();
                    }
                    username.setText("Connected account: " + displayName);
                    loadTwitchProfile(profileBox, profileImage, profileDisplayName,
                            profileUsername, profileUserId, profileDescription, profileLink, feedback);

                    connectButton.setText("Reconnect Twitch");
                    connectButton.setVisible(true);
                    connectButton.setManaged(true);
                    disconnectButton.setVisible(true);
                    disconnectButton.setManaged(true);
                } else {
                    status.setText("Twitch not connected");
                    status.setTextFill(Color.web(MUTED));
                    username.setText("");
                    profileBox.setVisible(false);
                    profileBox.setManaged(false);

                    connectButton.setText("Connect Twitch");
                    connectButton.setVisible(true);
                    connectButton.setManaged(true);
                    disconnectButton.setVisible(false);
                    disconnectButton.setManaged(false);
                }
            });
        });
        worker.setDaemon(true);
        worker.start();
    }

    private void loadTwitchProfile(
            VBox profileBox, ImageView profileImage, Label displayName,
            Label username, Label userId, Label description,
            Hyperlink profileLink, Label feedback) {
        if (sessionToken == null) return;

        profileBox.setVisible(true);
        profileBox.setManaged(true);
        displayName.setText("Loading Twitch profile...");

        Thread worker = new Thread(() -> {
            BackendAuthClient.TwitchProfileResult result =
                    backendAuthClient.getTwitchProfile(sessionToken);

            Platform.runLater(() -> {
                if (!result.successful()) {
                    displayName.setText("Unable to load Twitch profile");
                    feedback.setText(result.message());
                    return;
                }

                displayName.setText(result.displayName() == null || result.displayName().isBlank()
                        ? result.username() : result.displayName());
                username.setText("Username: " + result.username());
                userId.setText("Twitch User ID: " + result.twitchUserId());
                description.setText(result.description() == null || result.description().isBlank()
                        ? "No profile description provided." : result.description());

                if (result.profileImageUrl() != null && !result.profileImageUrl().isBlank()) {
                    try {
                        Image image = new Image(result.profileImageUrl(), true);
                        profileImage.setImage(image);
                    } catch (Exception ignored) {
                        profileImage.setImage(null);
                    }
                }

                profileLink.setOnAction(e -> {
                    try {
                        java.awt.Desktop.getDesktop().browse(java.net.URI.create(result.profileUrl()));
                    } catch (Exception ex) {
                        feedback.setText("Unable to open Twitch profile link.");
                    }
                });
                feedback.setText("Twitch profile information loaded.");
            });
        });
        worker.setDaemon(true);
        worker.start();
    }

    private VBox emptyState(String headingText, String bodyText) {
        VBox panel = new VBox(10);
        panel.setAlignment(Pos.CENTER_LEFT);
        panel.setPadding(new Insets(28));
        panel.setMaxWidth(Double.MAX_VALUE);
        panel.setStyle(
                "-fx-background-color: " + CARD + ";" +
                        "-fx-background-radius: 14; -fx-border-color: #292938;" +
                        "-fx-border-radius: 14;"
        );

        Label heading = new Label(headingText);
        heading.setTextFill(Color.web(TEXT));
        heading.setFont(Font.font("Arial", FontWeight.BOLD, 17));

        Label body = new Label(bodyText);
        body.setTextFill(Color.web(MUTED));
        body.setWrapText(true);
        body.setMaxWidth(760);

        panel.getChildren().addAll(heading, body);
        return panel;
    }

    private VBox infoCard(String headingText, String bodyText) {
        VBox card = new VBox(9);
        card.setPadding(new Insets(20));
        card.setMaxWidth(760);
        card.setStyle(
                "-fx-background-color: " + CARD + ";" +
                        "-fx-background-radius: 13; -fx-border-color: #292938;" +
                        "-fx-border-radius: 13;"
        );

        Label heading = new Label(headingText);
        heading.setTextFill(Color.web(TEXT));
        heading.setFont(Font.font("Arial", FontWeight.BOLD, 15));

        Label body = new Label(bodyText);
        body.setTextFill(Color.web(MUTED));
        body.setWrapText(true);

        card.getChildren().addAll(heading, body);
        return card;
    }

    private ScrollPane wrapInScrollPane(VBox content) {
        ScrollPane scrollPane = new ScrollPane(content);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle(
                "-fx-background: " + BACKGROUND + ";" +
                        "-fx-background-color: " + BACKGROUND + ";"
        );
        return scrollPane;
    }

    private VBox metricCard(String title, String value, String description) {
        VBox card = new VBox(12);
        card.setPadding(new Insets(20));
        card.setPrefHeight(125);
        card.setMinWidth(150);
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 13; -fx-border-color: #292938; -fx-border-radius: 13;");

        Label titleLabel = new Label(title);
        titleLabel.setTextFill(Color.web(MUTED));
        titleLabel.setFont(Font.font(12));
        Label valueLabel = new Label(value);
        valueLabel.setTextFill(Color.web(TEXT));
        valueLabel.setFont(Font.font("Arial", FontWeight.BOLD, 27));
        Label descriptionLabel = new Label(description);
        descriptionLabel.setTextFill(Color.web(MUTED));
        descriptionLabel.setFont(Font.font(11));
        card.getChildren().addAll(titleLabel, valueLabel, descriptionLabel);
        return card;
    }

    private Button navButton(String text, boolean selected) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setPadding(new Insets(12));
        String background = selected ? "#241b38" : "transparent";
        String foreground = selected ? "#ffffff" : MUTED;
        button.setStyle("-fx-background-color: " + background + "; -fx-text-fill: " + foreground + "; -fx-background-radius: 9; -fx-font-size: 13px; -fx-cursor: hand;");
        return button;
    }

    private Label smallLabel(String text) {
        Label label = new Label(text);
        label.setTextFill(Color.web(MUTED));
        label.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        label.setPadding(new Insets(5, 8, 5, 8));
        return label;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
