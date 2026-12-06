package omut.aichat.ui.controller;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.stage.Window;
import omut.aichat.chat.ChatSession;
import omut.aichat.ui.ChatViewBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatInputControllerTest {

    private ChatViewBuilder view;
    private ChatSession session;
    private ChatStatusController statusController;

    @BeforeAll
    static void initializeJavaFx() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ignored) {
            latch.countDown();
        }

        assertTrue(
                latch.await(10, TimeUnit.SECONDS),
                "JavaFX platform failed to start"
        );

        Platform.setImplicitExit(false);
    }

    @BeforeEach
    void setUp() throws Exception {
        runOnFxThreadAndWait(() -> {
            view = new ChatViewBuilder();
            session = mock(ChatSession.class);
            statusController = mock(ChatStatusController.class);

            Supplier<Window> windowSupplier = () -> null;

            ChatInputController controller = new ChatInputController(
                    view,
                    session,
                    statusController,
                    windowSupplier
            );

            controller.initialize();
        });
    }

    @Test
    void initializeShouldBindButtonActions() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.stopButton.fire();
            view.regenerateButton.fire();
        });

        verify(session).cancelCurrentRequest();
        verify(session).regenerateLast();
    }

    @Test
    void sendButtonShouldSendMessageAndClearInput() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("Hello, world!");
            when(statusController.isBusy()).thenReturn(false);

            view.sendButton.fire();

            assertEquals("", view.inputField.getText());
        });

        verify(session).send("Hello, world!");
        verify(statusController).isBusy();
    }

    @Test
    void inputFieldActionShouldSendMessageAndClearInput() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("Message from Enter");
            when(statusController.isBusy()).thenReturn(false);

            view.inputField.getOnAction().handle(new ActionEvent());

            assertEquals("", view.inputField.getText());
        });

        verify(session).send("Message from Enter");
    }

    @Test
    void sendButtonShouldIgnoreNullInput() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText(null);

            view.sendButton.fire();
        });

        verifyNoInteractions(session, statusController);
    }

    @Test
    void sendButtonShouldIgnoreEmptyInput() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("");

            view.sendButton.fire();
        });

        verifyNoInteractions(session, statusController);
    }

    @Test
    void sendButtonShouldIgnoreBlankInput() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("   \t\n");

            view.sendButton.fire();
        });

        verifyNoInteractions(session, statusController);
    }

    @Test
    void sendButtonShouldNotSendMessageWhenSessionIsBusy() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("Hello");
            when(statusController.isBusy()).thenReturn(true);

            view.sendButton.fire();

            assertEquals("Hello", view.inputField.getText());
        });

        verify(statusController).isBusy();
        verifyNoInteractions(session);
    }

    @Test
    void sendButtonShouldNotClearInputWhenSessionIsBusy() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("Pending message");
            when(statusController.isBusy()).thenReturn(true);

            view.sendButton.fire();

            assertEquals("Pending message", view.inputField.getText());
        });

        verify(session, never()).send(anyString());
    }

    @Test
    void sendButtonShouldSendOriginalTextWithoutTrimming() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("  Hello  ");
            when(statusController.isBusy()).thenReturn(false);

            view.sendButton.fire();
        });

        verify(session).send("  Hello  ");
    }

    @Test
    void sendButtonShouldClearInputAfterSuccessfulSend() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("Hello");
            when(statusController.isBusy()).thenReturn(false);

            view.sendButton.fire();

            assertTrue(view.inputField.getText().isEmpty());
        });

        verify(session).send("Hello");
    }

    @Test
    void sendButtonShouldNotClearInputWhenSendFails() throws Exception {
        runOnFxThreadAndWait(() -> {
            view.inputField.setText("Hello");
            when(statusController.isBusy()).thenReturn(false);
            doThrow(new RuntimeException("Send failed"))
                    .when(session).send("Hello");

            assertThrows(
                    RuntimeException.class,
                    () -> view.sendButton.fire()
            );

            assertEquals("Hello", view.inputField.getText());
        });
    }

    @Test
    void stopButtonShouldCancelCurrentRequest() throws Exception {
        runOnFxThreadAndWait(() -> view.stopButton.fire());

        verify(session).cancelCurrentRequest();
    }

    @Test
    void regenerateButtonShouldRegenerateLastMessage() throws Exception {
        runOnFxThreadAndWait(() -> view.regenerateButton.fire());

        verify(session).regenerateLast();
    }

    private static void runOnFxThreadAndWait(Runnable action)
            throws Exception {

        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();

        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });

        assertTrue(
                latch.await(10, TimeUnit.SECONDS),
                "Timed out waiting for JavaFX thread"
        );

        if (error.get() != null) {
            throw new AssertionError(
                    "Exception on JavaFX application thread",
                    error.get()
            );
        }
    }
}
