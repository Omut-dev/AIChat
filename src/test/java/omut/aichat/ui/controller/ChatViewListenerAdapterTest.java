package omut.aichat.ui.controller;

import javafx.application.Platform;
import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.NoticeLevel;
import omut.aichat.ui.presenter.ChatPresenter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatViewListenerAdapterTest {

    private static final long TIMEOUT_SECONDS = 5;

    @Mock
    private ChatStatusController statusController;

    @Mock
    private ChatPresenter presenter;

    @Mock
    private AIChatMessage message;

    @Mock
    private Runnable onClearedAction;

    @BeforeAll
    static void initializeJavaFx() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException exception) {
            latch.countDown();
        }

        if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            throw new IllegalStateException("JavaFX toolkit initialization timed out");
        }

        Platform.setImplicitExit(false);
    }

    @Test
    void onStatusChangedShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onStatusChanged(true);

        waitForJavaFx();

        verify(statusController).onStatusChanged(true);
    }

    @Test
    void onModelsLoadedShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();
        List<String> models = List.of("model-1", "model-2");

        adapter.onModelsLoaded(models);

        waitForJavaFx();

        verify(statusController).onModelsLoaded(models);
    }

    @Test
    void onModelChangedShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onModelChanged("model-1");

        waitForJavaFx();

        verify(statusController).onModelChanged("model-1");
    }

    @Test
    void onMessageShouldDelegateDirectlyToPresenter() {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onMessage(message);

        verify(presenter).onMessage(message);
    }

    @Test
    void onHistoryChangedShouldDelegateDirectlyToPresenter() {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onHistoryChanged();

        verify(presenter).onHistoryChanged();
    }

    @Test
    void onThinkingStartedShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onThinkingStarted();

        waitForJavaFx();

        verify(statusController).onThinkingStarted();
    }

    @Test
    void onThinkingFinishedShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onThinkingFinished();

        waitForJavaFx();

        verify(statusController).onThinkingFinished();
    }

    @Test
    void onNoticeShouldDelegateTextAndLevelToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onNotice("Notice text", NoticeLevel.INFO);

        waitForJavaFx();

        verify(statusController).onNotice("Notice text", NoticeLevel.INFO);
    }

    @Test
    void onClearedShouldDelegateToPresenterAndRunActionOnJavaFxThread()
            throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onCleared();

        verify(presenter).onCleared();

        waitForJavaFx();

        verify(onClearedAction).run();
    }

    @Test
    void onResponseTimeShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onResponseTime(1234L);

        waitForJavaFx();

        verify(statusController).onResponseTime(1234L);
    }

    @Test
    void onRequestCancelledShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onRequestCancelled();

        waitForJavaFx();

        verify(statusController).onRequestCancelled();
    }

    @Test
    void onTokensPerSecondShouldDelegateToStatusController() throws Exception {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onTokensPerSecond(42.5);

        waitForJavaFx();

        verify(statusController).onTokensPerSecond(42.5);
    }

    @Test
    void onTokenShouldDelegateDirectlyToPresenter() {
        ChatViewListenerAdapter adapter = createAdapter();

        adapter.onToken("chunk", "full text");

        verify(presenter).onToken("chunk", "full text");
    }

    private ChatViewListenerAdapter createAdapter() {
        return new ChatViewListenerAdapter(
                statusController,
                presenter,
                onClearedAction
        );
    }

    private static void waitForJavaFx() throws InterruptedException {
        assertTimeoutPreemptively(
                java.time.Duration.ofSeconds(TIMEOUT_SECONDS),
                () -> {
                    CountDownLatch latch = new CountDownLatch(1);
                    Platform.runLater(latch::countDown);

                    if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                        throw new AssertionError(
                                "JavaFX operation did not complete in time"
                        );
                    }
                }
        );
    }
}
