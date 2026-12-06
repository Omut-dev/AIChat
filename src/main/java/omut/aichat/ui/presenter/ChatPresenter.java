package omut.aichat.ui.presenter;

import javafx.application.Platform;
import javafx.scene.web.WebEngine;
import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.AssetLoader;
import omut.aichat.ui.ChatScripts;
import omut.aichat.ui.MarkdownRenderer;
import omut.aichat.ui.Theme;
import omut.aichat.ui.TranscriptJson;

import java.util.Objects;

/**
 * Connects {@link ChatSession} to the WebView. Handles transcript rendering,
 * streaming throttle, template reload, and JS bridge registration.
 * <p>
 * All methods must be called on the JavaFX Application Thread; internal
 * callbacks are already wrapped in {@link Platform#runLater(Runnable)}
 * where needed.
 * <p>
 * {@code afterRender} is invoked after every transcript re-render — used by
 * the view layer to re-apply the active search highlight.
 */
public class ChatPresenter {

    private static final long STREAM_RENDER_INTERVAL_NANOS = 80_000_000L;

    private final ChatSession session;
    private final AppConfig config;
    private final ChatScripts scripts;
    private final WebEngine engine;
    private final AssetLoader assets;
    private final MarkdownRenderer markdown;
    private final TranscriptJson transcriptJson;
    private final Runnable registerBridgeAction;
    private final Runnable afterRender;

    private volatile long lastStreamRenderNanos = 0;

    public ChatPresenter(
            ChatSession session,
            AppConfig config,
            ChatScripts scripts,
            WebEngine engine,
            AssetLoader assets,
            MarkdownRenderer markdown,
            TranscriptJson transcriptJson,
            Runnable registerBridgeAction,
            Runnable afterRender
    ) {
        this.session = Objects.requireNonNull(session);
        this.config = Objects.requireNonNull(config);
        this.scripts = Objects.requireNonNull(scripts);
        this.engine = Objects.requireNonNull(engine);
        this.assets = Objects.requireNonNull(assets);
        this.markdown = Objects.requireNonNull(markdown);
        this.transcriptJson = Objects.requireNonNull(transcriptJson);
        this.registerBridgeAction = Objects.requireNonNull(registerBridgeAction);
        this.afterRender = Objects.requireNonNull(afterRender);
    }

    public void onWebViewLoaded() {
        registerBridgeAction.run();
        renderTranscript();
        scripts.scrollToBottom();
    }

    @SuppressWarnings("unused")
    public void onMessage(AIChatMessage message) {
        Platform.runLater(this::renderTranscript);
    }

    public void onHistoryChanged() {
        Platform.runLater(this::renderTranscript);
    }

    public void onToken(String chunk, String fullText) {
        long now = System.nanoTime();
        if (now - lastStreamRenderNanos < STREAM_RENDER_INTERVAL_NANOS) {
            return;
        }
        lastStreamRenderNanos = now;

        Platform.runLater(() -> {
            String html = markdown.renderToHtml(fullText);
            scripts.updateStreamingMessage(html);
            scripts.scrollIfAtBottom();
        });
    }

    public void onCleared() {
        Platform.runLater(this::reloadTemplate);
    }

    public void renderTranscript() {
        String json = transcriptJson.toJson(session.getHistory());
        scripts.renderTranscript(json);
        afterRender.run();
    }

    public void reloadTemplate() {
        Theme theme = Theme.fromId(config.theme());
        engine.loadContent(assets.wrapInHtml("", theme, config));
    }
}
