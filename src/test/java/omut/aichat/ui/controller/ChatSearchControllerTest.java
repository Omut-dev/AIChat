package omut.aichat.ui.controller;

import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import omut.aichat.ui.ChatSearch;
import omut.aichat.ui.ChatViewBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ChatSearchControllerTest {

    private ChatViewBuilder view;
    private ChatSearch search;

    @BeforeAll
    static void initializeJavaFx() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException e) {
            latch.countDown();
        }

        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("JavaFX initialization timed out");
        }
    }

    @BeforeEach
    void setUp() throws InterruptedException {
        runOnFxThreadAndWait(() -> {
            view = new ChatViewBuilder();
            search = mock(ChatSearch.class);
            ChatSearchController controller = new ChatSearchController(view, search);
            controller.initialize();
        });
    }

    @Test
    void searchQueryChangeShouldUpdateMatches() throws InterruptedException {
        runOnFxThreadAndWait(() -> view.searchField.setText("hello"));

        verify(search).onSearchQueryChanged("hello");
    }

    @Test
    void enterShouldMoveToNextMatch() throws InterruptedException {
        runOnFxThreadAndWait(() ->
                fireKeyEvent(KeyCode.ENTER, false));

        verify(search).onSearchNext();
    }

    @Test
    void shiftEnterShouldMoveToPreviousMatch() throws InterruptedException {
        runOnFxThreadAndWait(() ->
                fireKeyEvent(KeyCode.ENTER, true));

        verify(search).onSearchPrev();
    }

    @Test
    void escapeShouldClearSearchAndFocusInput() throws InterruptedException {
        runOnFxThreadAndWait(() -> {
            view.searchField.setText("hello");
            fireKeyEvent(KeyCode.ESCAPE, false);
        });

        verify(search).onSearchQueryChanged("hello");
        verify(search).onSearchQueryChanged("");
    }

    @Test
    void previousButtonShouldMoveToPreviousMatch() throws InterruptedException {
        runOnFxThreadAndWait(() -> view.searchPrevButton.fire());

        verify(search).onSearchPrev();
    }

    @Test
    void nextButtonShouldMoveToNextMatch() throws InterruptedException {
        runOnFxThreadAndWait(() -> view.searchNextButton.fire());

        verify(search).onSearchNext();
    }

    private void fireKeyEvent(KeyCode keyCode, boolean shiftDown) {
        KeyEvent event = new KeyEvent(
                KeyEvent.KEY_PRESSED,
                keyCode.getChar(),
                keyCode.getName(),
                keyCode,
                shiftDown,
                false,
                false,
                false
        );

        view.searchField.fireEvent(event);
    }

    private void runOnFxThreadAndWait(Runnable action)
            throws InterruptedException {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }

        CountDownLatch latch = new CountDownLatch(1);

        Platform.runLater(() -> {
            try {
                action.run();
            } finally {
                latch.countDown();
            }
        });

        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("JavaFX operation timed out");
        }
    }
}
