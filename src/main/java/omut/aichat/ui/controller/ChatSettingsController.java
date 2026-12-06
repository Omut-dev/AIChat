package omut.aichat.ui.controller;

import javafx.application.HostServices;
import javafx.stage.Window;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.config.AppSettings;
import omut.aichat.ui.ChatDialogs;

import java.util.Objects;
import java.util.function.Supplier;

public class ChatSettingsController {

    private final ChatSession session;
    private final AppConfig config;
    private final HostServices hostServices;
    private final Supplier<Window> windowSupplier;
    private final ChatToolbarController toolbar;

    public ChatSettingsController(
            ChatSession session,
            AppConfig config,
            HostServices hostServices,
            Supplier<Window> windowSupplier,
            ChatToolbarController toolbar
    ) {
        this.session = Objects.requireNonNull(session);
        this.config = Objects.requireNonNull(config);
        this.hostServices = Objects.requireNonNull(hostServices);
        this.windowSupplier = Objects.requireNonNull(windowSupplier);
        this.toolbar = Objects.requireNonNull(toolbar);
    }

    public void initialize() {
        toolbar.setSettingsHandler(this::onSettings);
        toolbar.setAboutHandler(this::onAbout);
    }

    private void onSettings() {
        String promptBefore = config.systemPrompt();
        AppSettings current = new AppSettings(
                config.getBaseUrl(),
                config.temperature(),
                config.requestTimeoutMinutes(),
                config.historyMaxMessages(),
                config.attachMaxChars());
        AppSettings defaults = new AppSettings(
                config.defaultBaseUrl(),
                config.defaultTemperature(),
                config.defaultRequestTimeoutMinutes(),
                config.defaultHistoryMaxMessages(),
                config.defaultAttachMaxChars());
        AppSettings result = ChatDialogs.editSettings(
                windowSupplier.get(), current, defaults, config);
        if (result != null) {
            session.applySettings(result);
            if (!promptBefore.equals(config.systemPrompt())) {
                session.setSystemPrompt(config.systemPrompt());
            }
        }
        toolbar.refreshPromptSelector();
        toolbar.refreshServerSelector();
    }

    private void onAbout() {
        ChatDialogs.showAbout(windowSupplier.get(), hostServices);
    }
}
