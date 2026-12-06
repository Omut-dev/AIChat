package omut.aichat.ui.controller;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.web.WebEngine;
import omut.aichat.chat.ChatListener;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.AssetLoader;
import omut.aichat.ui.ChatScripts;
import omut.aichat.ui.ChatViewBuilder;
import omut.aichat.ui.MarkdownRenderer;
import omut.aichat.ui.Theme;
import omut.aichat.ui.TranscriptJson;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatViewControllerTest {

    @BeforeAll
    static void initializeJavaFx() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ignored) {
            latch.countDown();
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS));
    }

    @Test
    void buildShouldReturnRootAndRegisterSessionListener() throws Exception {
        runOnFxThread(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);
            ChatScripts scripts = mock(ChatScripts.class);
            AssetLoader assets = mock(AssetLoader.class);
            MarkdownRenderer markdown = mock(MarkdownRenderer.class);
            TranscriptJson transcriptJson = mock(TranscriptJson.class);

            WebEngine engine = view.chatView.getEngine();

            when(config.theme()).thenReturn(Theme.NORD_LIGHT.id());
            when(assets.wrapInHtml("", Theme.NORD_LIGHT, config))
                    .thenReturn("<html><body></body></html>");
            when(transcriptJson.toJson(anyList())).thenReturn("[]");

            ChatViewController controller = new ChatViewController(
                    view,
                    session,
                    config,
                    scripts,
                    engine,
                    assets,
                    markdown,
                    transcriptJson,
                    () -> null,
                    mock(Runnable.class),
                    mock(Runnable.class),
                    mock(Runnable.class),
                    createThemeItems(view)
            );

            Parent root = controller.build();

            assertNotNull(root);
            verify(assets).wrapInHtml("", Theme.NORD_LIGHT, config);
            verify(session).addListener(any(ChatListener.class));
        });
    }

    @Test
    void buildShouldExposeChildControllers() throws Exception {
        runOnFxThread(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);
            ChatScripts scripts = mock(ChatScripts.class);
            AssetLoader assets = mock(AssetLoader.class);
            MarkdownRenderer markdown = mock(MarkdownRenderer.class);
            TranscriptJson transcriptJson = mock(TranscriptJson.class);

            when(config.theme()).thenReturn(Theme.NORD_LIGHT.id());
            when(assets.wrapInHtml(anyString(), any(), same(config)))
                    .thenReturn("<html><body></body></html>");
            when(transcriptJson.toJson(anyList())).thenReturn("[]");

            ChatViewController controller = new ChatViewController(
                    view,
                    session,
                    config,
                    scripts,
                    view.chatView.getEngine(),
                    assets,
                    markdown,
                    transcriptJson,
                    () -> null,
                    mock(Runnable.class),
                    mock(Runnable.class),
                    mock(Runnable.class),
                    createThemeItems(view)
            );

            assertNotNull(controller.status());
            assertNotNull(controller.input());
            assertNotNull(controller.toolbar());
        });
    }

    @Test
    void constructorShouldRejectNullView() {
        assertThrows(NullPointerException.class, () ->
                new ChatViewController(
                        null,
                        mock(ChatSession.class),
                        mock(AppConfig.class),
                        mock(ChatScripts.class),
                        mock(WebEngine.class),
                        mock(AssetLoader.class),
                        mock(MarkdownRenderer.class),
                        mock(TranscriptJson.class),
                        () -> null,
                        () -> {},
                        () -> {},
                        () -> {},
                        Map.of()
                )
        );
    }

    @Test
    void constructorShouldRejectNullSession() {
        assertThrows(NullPointerException.class, () ->
                new ChatViewController(
                        mock(ChatViewBuilder.class),
                        null,
                        mock(AppConfig.class),
                        mock(ChatScripts.class),
                        mock(WebEngine.class),
                        mock(AssetLoader.class),
                        mock(MarkdownRenderer.class),
                        mock(TranscriptJson.class),
                        () -> null,
                        () -> {},
                        () -> {},
                        () -> {},
                        Map.of()
                )
        );
    }

    private static Map<Theme, RadioMenuItem> createThemeItems(ChatViewBuilder view) {
        Map<Theme, RadioMenuItem> items = new EnumMap<>(Theme.class);
        items.put(Theme.NORD_LIGHT, view.nordLightItem);
        items.put(Theme.NORD_DARK, view.nordDarkItem);
        items.put(Theme.PRIMER_LIGHT, view.primerLightItem);
        items.put(Theme.PRIMER_DARK, view.primerDarkItem);
        return items;
    }

    private static void runOnFxThread(Runnable action) throws Exception {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();

        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });

        assertTrue(latch.await(10, TimeUnit.SECONDS));

        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
