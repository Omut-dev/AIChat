package omut.aichat.ui.controller;

import javafx.application.Platform;
import omut.aichat.chat.ChatSession;
import omut.aichat.chat.NoticeLevel;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.ChatScripts;
import omut.aichat.ui.ChatViewBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatStatusControllerTest {

    private ChatViewBuilder view;
    private ChatSession session;
    private ChatScripts scripts;
    private ChatStatusController controller;

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ignored) {
            latch.countDown();
        }

        assertTrue(latch.await(5, TimeUnit.SECONDS),
                "JavaFX platform failed to start");
    }

    @BeforeEach
    void setUp() throws Exception {
        runOnFxThread(() -> {
            view = new ChatViewBuilder();
            session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);
            scripts = mock(ChatScripts.class);

            when(config.activeServerId()).thenReturn("server-1");
            when(config.serverName("server-1")).thenReturn("Test server");
            when(config.serverBaseUrl("server-1")).thenReturn(null);
            when(session.currentModel()).thenReturn("llama3");

            controller = new ChatStatusController(
                    view,
                    session,
                    config,
                    scripts
            );
        });
    }

    @Test
    void onStatusChangedShouldDisplayAvailableStatus() throws Exception {
        runOnFxThread(() -> controller.onStatusChanged(true));

        runOnFxThread(() -> {
            assertEquals(
                    "Status: Ollama is available (Test server, unknown)  |  Model: llama3",
                    view.statusLabel.getText()
            );
            assertTrue(view.statusLabel.getStyleClass().contains("status-available"));
            assertFalse(view.statusLabel.getStyleClass().contains("status-unknown"));
            assertFalse(view.statusLabel.getStyleClass().contains("status-unavailable"));
        });

        verify(session).loadModels();
    }

    @Test
    void onStatusChangedShouldDisplayUnavailableStatus() throws Exception {
        runOnFxThread(() -> controller.onStatusChanged(false));

        runOnFxThread(() -> {
            assertEquals(
                    "Status: Ollama is NOT available (Test server, unknown)",
                    view.statusLabel.getText()
            );
            assertTrue(view.statusLabel.getStyleClass().contains("status-unavailable"));
            assertFalse(view.statusLabel.getStyleClass().contains("status-available"));
            assertFalse(view.statusLabel.getStyleClass().contains("status-unknown"));
        });

        verify(session, never()).loadModels();
    }

    @Test
    void onStatusChangedShouldNotLoadModelsWhenSelectorIsNotEmpty()
            throws Exception {
        runOnFxThread(() -> {
            view.modelSelector.getItems().add("existing-model");
            controller.onStatusChanged(true);
        });

        verify(session, never()).loadModels();
    }

    @Test
    void onModelsLoadedShouldPopulateModelSelector() throws Exception {
        runOnFxThread(() -> controller.onModelsLoaded(
                List.of("llama3", "mistral", "qwen")
        ));

        runOnFxThread(() -> {
            assertEquals(
                    List.of("llama3", "mistral", "qwen"),
                    view.modelSelector.getItems()
            );
            assertEquals("llama3", view.modelSelector.getValue());
        });
    }

    @Test
    void onModelsLoadedShouldNotSetValueWhenListIsEmpty() throws Exception {
        runOnFxThread(() -> controller.onModelsLoaded(List.of()));

        runOnFxThread(() -> {
            assertTrue(view.modelSelector.getItems().isEmpty());
            assertNull(view.modelSelector.getValue());
        });
    }

    @Test
    void onModelChangedShouldUpdateStatus() throws Exception {
        runOnFxThread(() -> controller.onModelChanged("mistral"));

        runOnFxThread(() -> {
            assertEquals(
                    "Status: Ollama is available (Test server, unknown)  |  Model: mistral",
                    view.statusLabel.getText()
            );
            assertTrue(view.statusLabel.getStyleClass().contains("status-available"));
        });
    }

    @Test
    void onThinkingStartedShouldSetBusyState() throws Exception {
        runOnFxThread(() -> controller.onThinkingStarted());

        assertTrue(controller.isBusy());

        runOnFxThread(() -> {
            assertEquals("AI is thinking...", view.typingLabel.getText());
            assertFalse(view.stopButton.isDisabled());
        });

        verify(scripts).beginStreaming();
        verify(scripts).setBusy(true);
    }

    @Test
    void onThinkingFinishedShouldResetBusyState() throws Exception {
        runOnFxThread(() -> {
            controller.onThinkingStarted();
            controller.onThinkingFinished();
        });

        assertFalse(controller.isBusy());

        runOnFxThread(() -> {
            assertEquals("", view.typingLabel.getText());
            assertTrue(view.stopButton.isDisabled());
        });

        verify(scripts).beginStreaming();
        verify(scripts).setBusy(true);
        verify(scripts).setBusy(false);
    }

    @Test
    void onRequestCancelledShouldResetBusyState() throws Exception {
        runOnFxThread(() -> {
            controller.onThinkingStarted();
            controller.onRequestCancelled();
        });

        assertFalse(controller.isBusy());

        runOnFxThread(() -> {
            assertEquals("", view.typingLabel.getText());
            assertTrue(view.stopButton.isDisabled());
        });

        verify(scripts).beginStreaming();
        verify(scripts).setBusy(true);
        verify(scripts).setBusy(false);
    }

    @Test
    void onResponseTimeShouldUpdateLastResponseLabel() throws Exception {
        runOnFxThread(() -> controller.onResponseTime(1500));

        runOnFxThread(() ->
                assertTrue(view.lastResponseLabel.getText().startsWith("Last: "))
        );
    }

    @Test
    void onTokensPerSecondShouldFormatPositiveValue() throws Exception {
        runOnFxThread(() -> controller.onTokensPerSecond(25.678));

        runOnFxThread(() ->
                assertEquals("25.7 tok/s", view.speedLabel.getText())
        );
    }

    @Test
    void onTokensPerSecondShouldClearLabelForZeroValue() throws Exception {
        runOnFxThread(() -> controller.onTokensPerSecond(0));

        runOnFxThread(() ->
                assertEquals("", view.speedLabel.getText())
        );
    }

    @Test
    void onTokensPerSecondShouldClearLabelForNegativeValue() throws Exception {
        runOnFxThread(() -> controller.onTokensPerSecond(-1));

        runOnFxThread(() ->
                assertEquals("", view.speedLabel.getText())
        );
    }

    @Test
    void onNoticeShouldDisplayNotice() throws Exception {
        runOnFxThread(() ->
                controller.onNotice("Information", NoticeLevel.INFO)
        );

        runOnFxThread(() -> {
            assertEquals("Information", view.noticeLabel.getText());
            assertTrue(view.noticeLabel.getStyleClass().contains("notice-info"));
        });
    }

    @Test
    void showInfoShouldDisplayInfoNotice() throws Exception {
        runOnFxThread(() -> controller.showInfo("Information"));

        runOnFxThread(() -> {
            assertEquals("Information", view.noticeLabel.getText());
            assertTrue(view.noticeLabel.getStyleClass().contains("notice-info"));
        });
    }

    @Test
    void showSuccessShouldDisplaySuccessNotice() throws Exception {
        runOnFxThread(() -> controller.showSuccess("Completed"));

        runOnFxThread(() -> {
            assertEquals("Completed", view.noticeLabel.getText());
            assertTrue(view.noticeLabel.getStyleClass().contains("notice-success"));
        });
    }

    @Test
    void showErrorShouldDisplayErrorNotice() throws Exception {
        runOnFxThread(() -> controller.showError("Failed"));

        runOnFxThread(() -> {
            assertEquals("Failed", view.noticeLabel.getText());
            assertTrue(view.noticeLabel.getStyleClass().contains("notice-error"));
        });
    }

    @Test
    void clearNoticeShouldClearNoticeLabel() throws Exception {
        runOnFxThread(() -> {
            controller.showInfo("Information");
            controller.clearNotice();
        });

        runOnFxThread(() ->
                assertEquals("", view.noticeLabel.getText())
        );
    }

    @Test
    void updateControlsShouldNotFail() throws Exception {
        runOnFxThread(() -> controller.updateControls());
    }

    private static void runOnFxThread(Runnable action) throws Exception {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> exception = new AtomicReference<>();

        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                exception.set(throwable);
            } finally {
                latch.countDown();
            }
        });

        assertTrue(latch.await(5, TimeUnit.SECONDS),
                "JavaFX action timed out");

        if (exception.get() != null) {
            throw new AssertionError("JavaFX action failed", exception.get());
        }
    }
}
