package omut.aichat;

import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.service.LlmService;
import omut.aichat.service.OllamaLlmService;
import omut.aichat.ui.ChatView;
import omut.aichat.ui.Theme;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

public class AiChatApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(AiChatApp.class);

    private AppConfig config;
    private ChatSession session;

    @Override
    public void start(Stage stage) {
        config = new AppConfig();
        Theme.fromId(config.theme()).apply();
        LlmService llmService = new OllamaLlmService(config, config.selectedModel());
        session = new ChatSession(llmService, config);

        ChatView view = new ChatView(session, config, getHostServices());
        Parent root = view.build();

        Scene scene = new Scene(root, config.windowWidth(), config.windowHeight());
        scene.getStylesheets().add(
                Objects.requireNonNull(
                        getClass().getResource(config.applicationCssPath()),
                        config.applicationCssPath() + " not found on classpath"
                ).toExternalForm());

        stage.setTitle(config.windowTitle());
        stage.setScene(scene);
        stage.show();

        view.focusInput();
        log.info("AIChat started. Model: {}, base URL: {}",
                config.selectedModel(), config.getBaseUrl());
    }

    @Override
    public void stop() {
        log.info("AIChat shutting down");

        if (session != null) {
            session.shutdown();
        }

        if (config != null) {
            config.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}