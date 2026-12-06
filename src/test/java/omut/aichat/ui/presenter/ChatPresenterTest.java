package omut.aichat.ui.presenter;

import javafx.application.Platform;
import javafx.scene.web.WebEngine;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.AssetLoader;
import omut.aichat.ui.ChatScripts;
import omut.aichat.ui.MarkdownRenderer;
import omut.aichat.ui.Theme;
import omut.aichat.ui.TranscriptJson;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatPresenterTest {

    private static final long FX_TIMEOUT_SECONDS = 5;

    @Mock
    private ChatSession session;

    @Mock
    private AppConfig config;

    @Mock
    private ChatScripts scripts;

    @Mock
    private AssetLoader assets;

    @Mock
    private Runnable registerBridgeAction;

    @Mock
    private Runnable afterRender;

    private WebEngine engine;
    private ChatPresenter presenter;

    @BeforeAll
    static void initializeJavaFx() throws InterruptedException {
        CountDownLatch startupLatch = new CountDownLatch(1);

        try {
            Platform.startup(startupLatch::countDown);
        } catch (IllegalStateException exception) {
            startupLatch.countDown();
        }

        assertThat(startupLatch.await(FX_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                .as("JavaFX Toolkit startup")
                .isTrue();

        Platform.setImplicitExit(false);
    }

    @BeforeEach
    void setUp() {
        engine = mock(WebEngine.class);

        MarkdownRenderer markdown = new MarkdownRenderer();
        TranscriptJson transcriptJson = new TranscriptJson(markdown);

        presenter = new ChatPresenter(
                session,
                config,
                scripts,
                engine,
                assets,
                markdown,
                transcriptJson,
                registerBridgeAction,
                afterRender
        );
    }

    @Test
    void onWebViewLoadedShouldRegisterBridgeRenderTranscriptAndScrollToBottom()
            throws InterruptedException {

        when(session.getHistory()).thenReturn(List.of());

        runOnFxThreadAndWait(presenter::onWebViewLoaded);

        InOrder inOrder = inOrder(
                registerBridgeAction,
                scripts,
                afterRender
        );

        inOrder.verify(registerBridgeAction).run();
        inOrder.verify(scripts).renderTranscript("[]");
        inOrder.verify(afterRender).run();
        inOrder.verify(scripts).scrollToBottom();
    }

    @Test
    void renderTranscriptShouldRenderCurrentHistoryAndRunAfterRender()
            throws InterruptedException {

        when(session.getHistory()).thenReturn(List.of());

        runOnFxThreadAndWait(presenter::renderTranscript);

        verify(session).getHistory();
        verify(scripts).renderTranscript("[]");
        verify(afterRender).run();

        verifyNoInteractions(registerBridgeAction);
    }

    @Test
    void onMessageShouldScheduleTranscriptRendering()
            throws InterruptedException {

        when(session.getHistory()).thenReturn(List.of());

        runOnFxThreadAndWait(() -> presenter.onMessage(null));
        waitForFxEvents();

        verify(session).getHistory();
        verify(scripts).renderTranscript("[]");
        verify(afterRender).run();
    }

    @Test
    void onHistoryChangedShouldScheduleTranscriptRendering()
            throws InterruptedException {

        when(session.getHistory()).thenReturn(List.of());

        runOnFxThreadAndWait(presenter::onHistoryChanged);
        waitForFxEvents();

        verify(session).getHistory();
        verify(scripts).renderTranscript("[]");
        verify(afterRender).run();
    }

    @Test
    void onClearedShouldScheduleTemplateReload()
            throws InterruptedException {

        when(config.theme()).thenReturn("dark");
        when(assets.wrapInHtml(eq(""), any(Theme.class), same(config)))
                .thenReturn("<html>empty</html>");

        runOnFxThreadAndWait(presenter::onCleared);
        waitForFxEvents();

        verify(config).theme();
        verify(assets).wrapInHtml(eq(""), any(Theme.class), same(config));
        verify(engine).loadContent("<html>empty</html>");
    }

    @Test
    void onTokenShouldRenderOnlyFirstTokenWithinThrottleInterval()
            throws InterruptedException {

        Thread.sleep(100);

        runOnFxThreadAndWait(() -> {
            presenter.onToken("Hello", "Hello");
            presenter.onToken(" world", "Hello world");
        });

        waitForFxEvents();

        var htmlCaptor = org.mockito.ArgumentCaptor.forClass(String.class);

        verify(scripts).updateStreamingMessage(htmlCaptor.capture());
        assertThat(htmlCaptor.getValue()).contains("Hello");

        verify(scripts).scrollIfAtBottom();
    }

    private static void waitForFxEvents() throws InterruptedException {
        runOnFxThreadAndWait(() -> {
            // Wait until the scheduled streaming render has completed.
        });
    }

    private static void runOnFxThreadAndWait(Runnable action)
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

        assertThat(latch.await(FX_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                .as("JavaFX task completion")
                .isTrue();
    }
}
