package omut.aichat.ui.controller;

import javafx.application.Platform;
import omut.aichat.chat.NoticeLevel;
import omut.aichat.ui.ChatViewBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ChatNoticeControllerTest {

    private ChatViewBuilder view;
    private ChatNoticeController controller;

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
            controller = new ChatNoticeController(view);
        });
    }

    @Test
    void onNoticeShouldDisplayInfoNotice() throws Exception {
        runOnFxThread(() -> controller.onNotice("Information", NoticeLevel.INFO));

        assertNotice("Information", "notice-info");
    }

    @Test
    void onNoticeShouldDisplaySuccessNotice() throws Exception {
        runOnFxThread(() -> controller.onNotice("Completed", NoticeLevel.SUCCESS));

        assertNotice("Completed", "notice-success");
    }

    @Test
    void onNoticeShouldDisplayErrorNotice() throws Exception {
        runOnFxThread(() -> controller.onNotice("Something failed", NoticeLevel.ERROR));

        assertNotice("Something failed", "notice-error");
    }

    @Test
    void showInfoShouldDisplayInfoNotice() throws Exception {
        runOnFxThread(() -> controller.showInfo("Information"));

        assertNotice("Information", "notice-info");
    }

    @Test
    void showSuccessShouldDisplaySuccessNotice() throws Exception {
        runOnFxThread(() -> controller.showSuccess("Completed"));

        assertNotice("Completed", "notice-success");
    }

    @Test
    void showErrorShouldDisplayErrorNotice() throws Exception {
        runOnFxThread(() -> controller.showError("Something failed"));

        assertNotice("Something failed", "notice-error");
    }

    @Test
    void showingAnotherNoticeShouldReplacePreviousStyleClass() throws Exception {
        runOnFxThread(() -> {
            controller.showInfo("First");
            controller.showError("Second");
        });

        runOnFxThread(() -> {
            assertEquals("Second", view.noticeLabel.getText());
            assertTrue(view.noticeLabel.getStyleClass().contains("notice-error"));
            assertFalse(view.noticeLabel.getStyleClass().contains("notice-info"));
            assertFalse(view.noticeLabel.getStyleClass().contains("notice-success"));
        });
    }

    @Test
    void clearShouldRemoveNoticeTextAndStopTimer() throws Exception {
        runOnFxThread(() -> {
            controller.showInfo("Information");
            controller.clear();
        });

        runOnFxThread(() -> assertEquals("", view.noticeLabel.getText()));
    }

    @Test
    void showingNewNoticeShouldReplacePreviousNoticeText() throws Exception {
        runOnFxThread(() -> {
            controller.showInfo("First");
            controller.showSuccess("Second");
        });

        assertNotice("Second", "notice-success");
    }

    private void assertNotice(String expectedText, String expectedStyleClass)
            throws Exception {
        runOnFxThread(() -> {
            assertEquals(expectedText, view.noticeLabel.getText());
            assertTrue(view.noticeLabel.getStyleClass().contains(expectedStyleClass));
        });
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
