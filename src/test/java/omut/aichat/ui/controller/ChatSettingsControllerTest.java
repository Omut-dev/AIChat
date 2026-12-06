package omut.aichat.ui.controller;

import javafx.application.HostServices;
import javafx.stage.Window;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.config.AppSettings;
import omut.aichat.ui.ChatDialogs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ChatSettingsControllerTest {

    private ChatSession session;
    private AppConfig config;
    private HostServices hostServices;
    private Window window;
    private ChatToolbarController toolbar;
    private ChatSettingsController controller;

    @BeforeEach
    void setUp() {
        session = mock(ChatSession.class);
        config = mock(AppConfig.class);
        hostServices = mock(HostServices.class);
        window = mock(Window.class);
        Supplier<Window> windowSupplier = () -> window;
        toolbar = mock(ChatToolbarController.class);

        when(config.getBaseUrl()).thenReturn("http://localhost:11434");
        when(config.temperature()).thenReturn(0.7);
        when(config.requestTimeoutMinutes()).thenReturn(5);
        when(config.historyMaxMessages()).thenReturn(20);
        when(config.attachMaxChars()).thenReturn(1000);

        when(config.defaultBaseUrl()).thenReturn("http://localhost:11434");
        when(config.defaultTemperature()).thenReturn(0.7);
        when(config.defaultRequestTimeoutMinutes()).thenReturn(5);
        when(config.defaultHistoryMaxMessages()).thenReturn(20);
        when(config.defaultAttachMaxChars()).thenReturn(1000);

        controller = new ChatSettingsController(
                session,
                config,
                hostServices,
                windowSupplier,
                toolbar
        );
    }

    @Test
    void initializeShouldRegisterSettingsAndAboutHandlers() {
        controller.initialize();

        ArgumentCaptor<Runnable> settingsHandler =
                ArgumentCaptor.forClass(Runnable.class);
        ArgumentCaptor<Runnable> aboutHandler =
                ArgumentCaptor.forClass(Runnable.class);

        verify(toolbar).setSettingsHandler(settingsHandler.capture());
        verify(toolbar).setAboutHandler(aboutHandler.capture());

        assertNotNull(settingsHandler.getValue());
        assertNotNull(aboutHandler.getValue());
    }

    @Test
    void settingsShouldApplyResultAndRefreshSelectors() {
        AppSettings result = settings(
        );

        when(config.systemPrompt()).thenReturn("Original prompt");

        try (MockedStatic<ChatDialogs> dialogs = mockStatic(ChatDialogs.class)) {
            dialogs.when(() -> ChatDialogs.editSettings(
                    eq(window),
                    any(AppSettings.class),
                    any(AppSettings.class),
                    eq(config)
            )).thenReturn(result);

            controller.initialize();
            invokeSettingsHandler();

            verify(session).applySettings(result);
            verify(session, never()).setSystemPrompt(anyString());
            verify(toolbar).refreshPromptSelector();
            verify(toolbar).refreshServerSelector();

            dialogs.verify(() -> ChatDialogs.editSettings(
                    eq(window),
                    any(AppSettings.class),
                    any(AppSettings.class),
                    eq(config)
            ));
        }
    }

    @Test
    void settingsShouldUpdateSystemPromptWhenItChanges() {
        AppSettings result = settings(
        );

        when(config.systemPrompt())
                .thenReturn("Original prompt", "Updated prompt");

        try (MockedStatic<ChatDialogs> dialogs = mockStatic(ChatDialogs.class)) {
            dialogs.when(() -> ChatDialogs.editSettings(
                    any(),
                    any(AppSettings.class),
                    any(AppSettings.class),
                    any(AppConfig.class)
            )).thenReturn(result);

            controller.initialize();
            invokeSettingsHandler();

            verify(session).applySettings(result);
            verify(session).setSystemPrompt("Updated prompt");
            verify(toolbar).refreshPromptSelector();
            verify(toolbar).refreshServerSelector();
        }
    }

    @Test
    void settingsShouldNotApplyChangesWhenDialogIsCancelled() {
        when(config.systemPrompt()).thenReturn("Original prompt");

        try (MockedStatic<ChatDialogs> dialogs = mockStatic(ChatDialogs.class)) {
            dialogs.when(() -> ChatDialogs.editSettings(
                    any(),
                    any(AppSettings.class),
                    any(AppSettings.class),
                    any(AppConfig.class)
            )).thenReturn(null);

            controller.initialize();
            invokeSettingsHandler();

            verifyNoInteractions(session);
            verify(toolbar).refreshPromptSelector();
            verify(toolbar).refreshServerSelector();
        }
    }

    @Test
    void aboutShouldOpenDialogWithWindowAndHostServices() {
        try (MockedStatic<ChatDialogs> dialogs = mockStatic(ChatDialogs.class)) {
            controller.initialize();
            invokeAboutHandler();

            dialogs.verify(() -> ChatDialogs.showAbout(window, hostServices));
        }
    }

    private void invokeSettingsHandler() {
        ArgumentCaptor<Runnable> captor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(toolbar).setSettingsHandler(captor.capture());
        captor.getValue().run();
    }

    private void invokeAboutHandler() {
        ArgumentCaptor<Runnable> captor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(toolbar).setAboutHandler(captor.capture());
        captor.getValue().run();
    }

    private AppSettings settings() {
        return new AppSettings(
                "http://localhost:11434",
                0.7,
                5,
                20,
                1000
        );
    }
}
