package omut.aichat.ui.controller;

import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import omut.aichat.ui.ChatViewBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatHotkeyControllerTest {

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException e) {
            latch.countDown();
        }

        assertTrue(
                latch.await(10, TimeUnit.SECONDS),
                "JavaFX Toolkit initialization timed out"
        );
    }

    @Test
    void ctrlLShouldRunClearActionAndConsumeEvent() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            AtomicInteger clearCalls = new AtomicInteger();
            AtomicInteger eventHandlerCalls = new AtomicInteger();

            ChatHotkeyController controller = new ChatHotkeyController(view, clearCalls::incrementAndGet);

            StackPane root = new StackPane();
            controller.install(root);

            root.addEventHandler(
                    KeyEvent.KEY_PRESSED,
                    _ -> eventHandlerCalls.incrementAndGet()
            );

            root.fireEvent(keyEvent(KeyCode.L, true));

            assertEquals(1, clearCalls.get());
            assertEquals(0, eventHandlerCalls.get());
        });
    }

    @Test
    void ctrlKShouldConsumeEvent() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();

            ChatHotkeyController controller = new ChatHotkeyController(view, () -> { });

            StackPane root = new StackPane();
            controller.install(root);

            AtomicInteger eventHandlerCalls = new AtomicInteger();
            root.addEventHandler(
                    KeyEvent.KEY_PRESSED,
                    _ -> eventHandlerCalls.incrementAndGet()
            );

            root.fireEvent(keyEvent(KeyCode.K, true));

            assertEquals(0, eventHandlerCalls.get());
        });
    }

    @Test
    void escapeShouldConsumeEvent() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();

            ChatHotkeyController controller = new ChatHotkeyController(view, () -> { });

            StackPane root = new StackPane();
            controller.install(root);

            AtomicInteger eventHandlerCalls = new AtomicInteger();
            root.addEventHandler(
                    KeyEvent.KEY_PRESSED,
                    _ -> eventHandlerCalls.incrementAndGet()
            );

            root.fireEvent(keyEvent(KeyCode.ESCAPE, false));

            assertEquals(0, eventHandlerCalls.get());
        });
    }

    @Test
    void unrelatedKeyShouldNotTriggerActionsOrConsumeEvent() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            AtomicInteger clearCalls = new AtomicInteger();
            AtomicInteger eventHandlerCalls = new AtomicInteger();

            ChatHotkeyController controller = new ChatHotkeyController(view, clearCalls::incrementAndGet);

            StackPane root = new StackPane();
            controller.install(root);

            root.addEventHandler(
                    KeyEvent.KEY_PRESSED,
                    _ -> eventHandlerCalls.incrementAndGet()
            );

            root.fireEvent(keyEvent(KeyCode.A, false));

            assertEquals(0, clearCalls.get());
            assertEquals(1, eventHandlerCalls.get());
        });
    }

    @Test
    void kWithoutControlShouldNotConsumeEvent() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();

            ChatHotkeyController controller = new ChatHotkeyController(view, () -> { });

            StackPane root = new StackPane();
            controller.install(root);

            AtomicInteger eventHandlerCalls = new AtomicInteger();

            root.addEventHandler(
                    KeyEvent.KEY_PRESSED,
                    _ -> eventHandlerCalls.incrementAndGet()
            );

            root.fireEvent(keyEvent(KeyCode.K, false));

            assertEquals(1, eventHandlerCalls.get());
        });
    }


    @Test
    void ctrlAShouldNotConsumeEvent() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();

            ChatHotkeyController controller = new ChatHotkeyController(view, () -> { });

            StackPane root = new StackPane();
            controller.install(root);

            AtomicInteger eventHandlerCalls = new AtomicInteger();

            root.addEventHandler(
                    KeyEvent.KEY_PRESSED,
                    _ -> eventHandlerCalls.incrementAndGet()
            );

            root.fireEvent(keyEvent(KeyCode.A, true));

            assertEquals(1, eventHandlerCalls.get());
        });
    }


    private static KeyEvent keyEvent(KeyCode code, boolean controlDown) {
        return new KeyEvent(
                KeyEvent.KEY_PRESSED,
                "",
                "",
                code,
                false,
                controlDown,
                false,
                false
        );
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

        assertTrue(
                latch.await(10, TimeUnit.SECONDS),
                "JavaFX action timed out"
        );

        if (error.get() != null) {
            throw new AssertionError("JavaFX action failed", error.get());
        }
    }
}
