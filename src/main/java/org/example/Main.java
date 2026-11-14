package org.example;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import org.example.models.User;
import org.example.services.BackendAuthClient;
import org.example.services.RegistrationService;

import java.sql.SQLException;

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

        content.getChildren().addAll(header, banner, metrics, chartContainer, activity);
        root.setCenter(wrapInScrollPane(content));

        primaryStage.setScene(new Scene(root, 1440, 900));
        primaryStage.setTitle("StreamForge | Creator Dashboard");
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
        HBox cards = new HBox(14,
                metricCard("Total Streams", "--", "No platform connected"),
                metricCard("Hours Streamed", "--", "No platform connected"),
                metricCard("Average Viewers", "--", "No platform connected")
        );
        content.getChildren().addAll(cards, emptyState(
                "No streams to display yet",
                "Connect your Twitch account to import the stream history available through the platform."
        ));
    }

    private void buildAnalyticsPage(VBox content) {
        HBox cards = new HBox(14,
                metricCard("Follower Growth", "--", "Awaiting platform data"),
                metricCard("Average Viewers", "--", "Awaiting platform data"),
                metricCard("Engagement", "--", "Awaiting platform data")
        );
        content.getChildren().addAll(cards, emptyState(
                "Your analytics will appear here",
                "Once a creator platform is connected, StreamForge can show the metrics that platform makes available."
        ));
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
                connectButton, disconnectButton, refreshButton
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
                                    connectButton, disconnectButton, refreshButton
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
                connectButton, refreshButton, disconnectButton, twitchFeedback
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
                connectButton, disconnectButton, refreshButton
        );
    }

    private void refreshTwitchStatus(
            Label status,
            Label username,
            Label feedback,
            Button connectButton,
            Button disconnectButton,
            Button refreshButton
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

                    connectButton.setText("Reconnect Twitch");
                    connectButton.setVisible(true);
                    connectButton.setManaged(true);
                    disconnectButton.setVisible(true);
                    disconnectButton.setManaged(true);
                } else {
                    status.setText("Twitch not connected");
                    status.setTextFill(Color.web(MUTED));
                    username.setText("");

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
