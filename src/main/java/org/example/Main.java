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

import org.example.models.User;
import org.example.services.BackendAuthClient;
import org.example.services.RegistrationService;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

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
                metricCard("Average Viewers", "--", "Connect a platform"),
                metricCard("New Followers", "--", "Connect a platform"),
                metricCard("Content Views", "--", "Connect a platform"),
                metricCard("Engagement Score", "--", "Awaiting data")
        );

        VBox chartContainer = new VBox(14);
        chartContainer.setPadding(new Insets(20));
        chartContainer.setStyle(
                "-fx-background-color: " + CARD + ";" +
                        "-fx-background-radius: 14; -fx-border-color: #272735;" +
                        "-fx-border-radius: 14;"
        );

        Label chartHeading = new Label("PERFORMANCE OVERVIEW");
        chartHeading.setTextFill(Color.web(PURPLE));
        chartHeading.setFont(Font.font("Arial", FontWeight.BOLD, 11));

        Label chartTitle = new Label("Audience performance preview");
        chartTitle.setTextFill(Color.web(TEXT));
        chartTitle.setFont(Font.font("Arial", FontWeight.BOLD, 17));

        NumberAxis xAxis = new NumberAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("Time");
        yAxis.setLabel("Performance");
        xAxis.setTickLabelFill(Color.web(MUTED));
        yAxis.setTickLabelFill(Color.web(MUTED));

        LineChart<Number, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setTitle("");
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setCreateSymbols(true);
        chart.setPrefHeight(300);
        chart.setStyle("-fx-background-color: transparent;");

        XYChart.Series<Number, Number> series = new XYChart.Series<>();
        series.setName("Sample preview data");
        series.getData().add(new XYChart.Data<>(1, 5));
        series.getData().add(new XYChart.Data<>(2, 9));
        series.getData().add(new XYChart.Data<>(3, 8));
        series.getData().add(new XYChart.Data<>(4, 14));
        series.getData().add(new XYChart.Data<>(5, 18));
        series.getData().add(new XYChart.Data<>(6, 16));
        series.getData().add(new XYChart.Data<>(7, 23));
        series.getData().add(new XYChart.Data<>(8, 27));
        chart.getData().add(series);

        Label sampleNotice = new Label(
                "Preview chart only — connect a creator platform to display your actual analytics."
        );
        sampleNotice.setTextFill(Color.web(MUTED));
        sampleNotice.setFont(Font.font(11));
        chartContainer.getChildren().addAll(chartHeading, chartTitle, chart, sampleNotice);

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
        Button settings = navButton("⚙   Settings", selectedPage.equals("Settings"));

        dashboard.setOnAction(e -> showDashboard(user));
        streams.setOnAction(e -> showSection(user, "Streams"));
        analytics.setOnAction(e -> showSection(user, "Analytics"));
        recommendations.setOnAction(e -> showSection(user, "Recommendations"));
        clips.setOnAction(e -> showSection(user, "Clips"));
        schedule.setOnAction(e -> showSection(user, "Schedule"));
        settings.setOnAction(e -> showSection(user, "Settings"));

        navigation.getChildren().addAll(
                workspace, dashboard, streams, analytics,
                recommendations, clips, schedule, settings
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
        HBox unavailable = new HBox(14);
        VBox followerPanel = infoCard("Follower growth", "Follower history is not currently being collected by StreamForge. This panel will populate once follower snapshots are implemented.");
        VBox chatPanel = infoCard("Chat activity", "Chat message data is not currently being collected. StreamForge will display this chart once chat tracking is implemented.");
        followerPanel.setMaxWidth(Double.MAX_VALUE); chatPanel.setMaxWidth(Double.MAX_VALUE);
        unavailable.getChildren().addAll(followerPanel, chatPanel);
        HBox.setHgrow(followerPanel, Priority.ALWAYS); HBox.setHgrow(chatPanel, Priority.ALWAYS);

        analyticsRoot.getChildren().addAll(filters, status, metricCards, chartsRow, durationChartPanel, gameRankings, unavailable);
        content.getChildren().add(analyticsRoot);

        apply.setOnAction(e -> refreshAnalyticsView(dateFilter, gameFilter, durationFilter, metricCards,
                viewerChartPanel, gameChartPanel, durationChartPanel, gameRankings, status));
        refresh.setOnAction(e -> loadAnalyticsData(dateFilter, gameFilter, durationFilter, metricCards,
                viewerChartPanel, gameChartPanel, durationChartPanel, gameRankings, status, true));
        loadAnalyticsData(dateFilter, gameFilter, durationFilter, metricCards,
                viewerChartPanel, gameChartPanel, durationChartPanel, gameRankings, status, false);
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
                                  HBox cards, VBox viewerPanel, VBox gamePanel, VBox durationPanel, VBox rankingPanel,
                                  Label status, boolean showLoading) {
        if (sessionToken == null || sessionToken.isBlank()) { status.setText("Session unavailable. Please sign in again."); return; }
        if (showLoading) status.setText("Refreshing analytics...");
        Thread worker = new Thread(() -> {
            BackendAuthClient.StreamHistoryResult result = backendAuthClient.getStreamHistory(sessionToken);
            Platform.runLater(() -> {
                if (result == null || !result.successful()) { status.setText(result == null ? "Could not retrieve stream history." : result.message()); return; }
                java.util.List<BackendAuthClient.StreamHistoryRecord> tracked = result.records().stream()
                        .filter(r -> "tracked".equalsIgnoreCase(r.streamSource()) && r.viewerSamples() > 0).toList();
                java.util.List<String> games = tracked.stream().map(r -> safeText(r.gameName(), "Unknown game")).distinct().sorted().toList();
                String previous = gameFilter.getValue();
                gameFilter.getItems().setAll("All games"); gameFilter.getItems().addAll(games);
                gameFilter.setValue(previous != null && gameFilter.getItems().contains(previous) ? previous : "All games");
                renderAnalytics(tracked, dateFilter, gameFilter, durationFilter, cards, viewerPanel, gamePanel, durationPanel, rankingPanel, status);
            });
        }, "analytics-data-loader"); worker.setDaemon(true); worker.start();
    }

    private void refreshAnalyticsView(ComboBox<String> dateFilter, ComboBox<String> gameFilter, ComboBox<String> durationFilter,
                                     HBox cards, VBox viewerPanel, VBox gamePanel, VBox durationPanel, VBox rankingPanel, Label status) {
        // Fetch fresh records on filter application so this page never relies on fabricated chart values.
        loadAnalyticsData(dateFilter, gameFilter, durationFilter, cards, viewerPanel, gamePanel, durationPanel, rankingPanel, status, true);
    }

    private void renderAnalytics(java.util.List<BackendAuthClient.StreamHistoryRecord> records,
                                ComboBox<String> dateFilter, ComboBox<String> gameFilter, ComboBox<String> durationFilter,
                                HBox cards, VBox viewerPanel, VBox gamePanel, VBox durationPanel, VBox rankingPanel, Label status) {
        java.time.LocalDate cutoff = switch (dateFilter.getValue()) {
            case "Last 7 days" -> java.time.LocalDate.now().minusDays(7);
            case "Last 30 days" -> java.time.LocalDate.now().minusDays(30);
            case "Last 90 days" -> java.time.LocalDate.now().minusDays(90);
            default -> null;
        };
        java.util.List<BackendAuthClient.StreamHistoryRecord> filtered = records.stream().filter(r -> {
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

        if (filtered.isEmpty()) {
            Label empty = new Label("No tracked streams match these filters yet."); empty.setTextFill(Color.web(MUTED));
            viewerPanel.getChildren().add(empty); gamePanel.getChildren().add(new Label("No game data for these filters."));
            durationPanel.getChildren().add(new Label("No duration data for these filters.")); rankingPanel.getChildren().add(new Label("No games to rank yet."));
            status.setText("No tracked streams match the selected filters."); return;
        }
        CategoryAxis x = new CategoryAxis(); NumberAxis y = new NumberAxis();
        x.setLabel("Stream date"); y.setLabel("Viewers"); x.setTickLabelFill(Color.web(MUTED)); y.setTickLabelFill(Color.web(MUTED));
        LineChart<String, Number> trend = new LineChart<>(x, y); trend.setLegendVisible(true); trend.setAnimated(false); trend.setCreateSymbols(true); trend.setPrefHeight(320);
        XYChart.Series<String, Number> averages = new XYChart.Series<>(); averages.setName("Average viewers");
        XYChart.Series<String, Number> peaks = new XYChart.Series<>(); peaks.setName("Peak viewers");
        for (var r : filtered) { String date = formatEasternDate(r.startedAt()); if (date.length() > 10) date = date.substring(0, 10); averages.getData().add(new XYChart.Data<>(date, r.averageViewers())); peaks.getData().add(new XYChart.Data<>(date, r.peakViewers())); }
        trend.getData().addAll(averages, peaks); viewerPanel.getChildren().add(trend);

        java.util.Map<String, java.util.List<BackendAuthClient.StreamHistoryRecord>> byGame = filtered.stream().collect(java.util.stream.Collectors.groupingBy(r -> safeText(r.gameName(), "Unknown game")));
        java.util.List<java.util.Map.Entry<String, java.util.List<BackendAuthClient.StreamHistoryRecord>>> ranked = byGame.entrySet().stream().sorted((a,b) -> Double.compare(b.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers).average().orElse(0), a.getValue().stream().mapToInt(BackendAuthClient.StreamHistoryRecord::averageViewers).average().orElse(0))).toList();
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
        status.setText("Showing " + count + " tracked stream(s). Charts use recorded viewer snapshots; imported VODs without snapshots are excluded."); status.setTextFill(Color.web(MUTED));
    }

    private void buildRecommendationsPage(VBox content) {
        content.getChildren().addAll(
                infoCard("Content opportunities",
                        "StreamForge will identify topics, games, and content patterns that perform well for your audience."),
                infoCard("Streaming schedule",
                        "Recommendations will use your available stream history to help identify useful days and times."),
                infoCard("Growth suggestions",
                        "Actionable suggestions will be generated from your connected platform data. No recommendations are generated from sample data.")
        );
        content.getChildren().add(emptyState(
                "Recommendations are waiting for your data",
                "Connect a creator platform to start generating personalized suggestions."
        ));
    }

    private void buildClipsPage(VBox content) {
        content.getChildren().add(emptyState(
                "No clips available",
                "When a supported platform provides your clip data, eligible clips will be organized here."
        ));
    }

    private void buildSchedulePage(VBox content) {
        content.getChildren().addAll(
                infoCard("Your streaming calendar",
                        "Your upcoming streaming sessions and planning tools will be shown here."),
                emptyState("No schedule added",
                        "Scheduling tools are coming next. You can use this section as the home for your streaming plan.")
        );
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
