package omut.aichat.ui.controller;

import javafx.application.Platform;
import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.ChatSession;
import omut.aichat.ui.ChatViewBuilder;
import omut.aichat.ui.PromptItem;
import omut.aichat.ui.ServerItem;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatControlsControllerTest {

    @Mock
    private ChatSession session;

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException e) {
            latch.countDown();
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS),
                "JavaFX Toolkit initialization timed out");
    }

    @Test
    void updateShouldDisableControlsWhenBusy() throws Exception {
        AIChatMessage message = assistantMessage();
        when(session.getHistory()).thenReturn(List.of(message));

        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = createViewWithItems();
            ChatControlsController controller =
                    new ChatControlsController(view, session);

            controller.update(true, true);

            assertTrue(view.inputField.isDisabled());
            assertTrue(view.attachButton.isDisabled());
            assertTrue(view.sendButton.isDisabled());
            assertTrue(view.clearButton.isDisabled());
            assertTrue(view.saveButton.isDisabled());
            assertFalse(view.copyLastButton.isDisabled());
            assertTrue(view.regenerateButton.isDisabled());
            assertTrue(view.modelSelector.isDisabled());
            assertTrue(view.serverSelector.isDisabled());
            assertTrue(view.promptSelector.isDisabled());
        });
    }

    @Test
    void updateShouldLockInputWhenLlmIsUnavailable() throws Exception {
        AIChatMessage message = assistantMessage();
        when(session.getHistory()).thenReturn(List.of(message));

        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = createViewWithItems();
            ChatControlsController controller =
                    new ChatControlsController(view, session);

            controller.update(false, false);

            assertTrue(view.inputField.isDisabled());
            assertTrue(view.attachButton.isDisabled());
            assertTrue(view.sendButton.isDisabled());
            assertFalse(view.clearButton.isDisabled());
            assertFalse(view.saveButton.isDisabled());
            assertFalse(view.copyLastButton.isDisabled());
            assertTrue(view.regenerateButton.isDisabled());
            assertTrue(view.modelSelector.isDisabled());
            assertFalse(view.serverSelector.isDisabled());
            assertFalse(view.promptSelector.isDisabled());
        });
    }

    @Test
    void updateShouldEnableControlsWhenIdleAndLlmAvailable()
            throws Exception {
        AIChatMessage message = assistantMessage();
        when(session.getHistory()).thenReturn(List.of(message));

        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = createViewWithItems();
            ChatControlsController controller =
                    new ChatControlsController(view, session);

            controller.update(false, true);

            assertFalse(view.inputField.isDisabled());
            assertFalse(view.attachButton.isDisabled());
            assertFalse(view.sendButton.isDisabled());
            assertFalse(view.clearButton.isDisabled());
            assertFalse(view.saveButton.isDisabled());
            assertFalse(view.copyLastButton.isDisabled());
            assertFalse(view.regenerateButton.isDisabled());
            assertFalse(view.modelSelector.isDisabled());
            assertFalse(view.serverSelector.isDisabled());
            assertFalse(view.promptSelector.isDisabled());
        });
    }

    @Test
    void updateShouldDisableCopyAndRegenerateWithoutAssistantMessage()
            throws Exception {
        AIChatMessage message = userMessage();
        when(session.getHistory()).thenReturn(List.of(message));

        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = createViewWithItems();
            ChatControlsController controller =
                    new ChatControlsController(view, session);

            controller.update(false, true);

            assertTrue(view.copyLastButton.isDisabled());
            assertTrue(view.regenerateButton.isDisabled());
            assertFalse(view.inputField.isDisabled());
            assertFalse(view.sendButton.isDisabled());
        });
    }

    @Test
    void updateShouldDisableSelectorsWhenTheirItemListsAreEmpty()
            throws Exception {
        AIChatMessage message = assistantMessage();
        when(session.getHistory()).thenReturn(List.of(message));

        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatControlsController controller =
                    new ChatControlsController(view, session);

            controller.update(false, true);

            assertTrue(view.modelSelector.isDisabled());
            assertTrue(view.serverSelector.isDisabled());
            assertTrue(view.promptSelector.isDisabled());
        });
    }

    private static ChatViewBuilder createViewWithItems() {
        ChatViewBuilder view = new ChatViewBuilder();

        view.modelSelector.getItems().add("test-model");
        view.serverSelector.getItems().add(mock(ServerItem.class));
        view.promptSelector.getItems().add(mock(PromptItem.class));

        return view;
    }

    private static AIChatMessage assistantMessage() {
        AIChatMessage message = mock(AIChatMessage.class);
        when(message.role()).thenReturn(AIChatMessage.Role.ASSISTANT);
        return message;
    }

    private static AIChatMessage userMessage() {
        AIChatMessage message = mock(AIChatMessage.class);
        when(message.role()).thenReturn(AIChatMessage.Role.USER);
        return message;
    }

    private static void runOnFxThreadAndWait(Runnable action)
            throws InterruptedException {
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

        assertTrue(latch.await(10, TimeUnit.SECONDS),
                "JavaFX action timed out");

        if (error.get() != null) {
            throw new AssertionError("JavaFX action failed", error.get());
        }
    }
}
