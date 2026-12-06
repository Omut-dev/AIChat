package omut.aichat.ui.controller;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.control.ComboBox;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.ChatViewBuilder;
import omut.aichat.ui.PromptItem;
import omut.aichat.ui.ServerItem;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatToolbarControllerTest {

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
    void constructorShouldRejectNullView() throws Exception {
        runOnFxThreadAndWait(() ->
                assertThrows(
                        NullPointerException.class,
                        () -> new ChatToolbarController(
                                null,
                                mock(ChatSession.class),
                                mock(AppConfig.class)
                        )
                )
        );
    }

    @Test
    void constructorShouldRejectNullSession() throws Exception {
        runOnFxThreadAndWait(() ->
                assertThrows(
                        NullPointerException.class,
                        () -> new ChatToolbarController(
                                new ChatViewBuilder(),
                                null,
                                mock(AppConfig.class)
                        )
                )
        );
    }

    @Test
    void constructorShouldRejectNullConfig() throws Exception {
        runOnFxThreadAndWait(() ->
                assertThrows(
                        NullPointerException.class,
                        () -> new ChatToolbarController(
                                new ChatViewBuilder(),
                                mock(ChatSession.class),
                                null
                        )
                )
        );
    }

    @Test
    void settersShouldRejectNullHandlers() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatToolbarController controller = createController(
                    new ChatViewBuilder(),
                    mock(ChatSession.class),
                    mock(AppConfig.class)
            );

            assertThrows(
                    NullPointerException.class,
                    () -> controller.setSettingsHandler(null)
            );
            assertThrows(
                    NullPointerException.class,
                    () -> controller.setAboutHandler(null)
            );
            assertThrows(
                    NullPointerException.class,
                    () -> controller.setSaveHandler(null)
            );
            assertThrows(
                    NullPointerException.class,
                    () -> controller.setCopyLastHandler(null)
            );
        });
    }

    @Test
    void initializeShouldBindButtonAndMenuActions() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = emptyConfig();

            AtomicInteger settingsCalls = new AtomicInteger();
            AtomicInteger aboutCalls = new AtomicInteger();
            AtomicInteger saveCalls = new AtomicInteger();
            AtomicInteger copyCalls = new AtomicInteger();

            ChatToolbarController controller =
                    createController(view, session, config);

            controller.setSettingsHandler(settingsCalls::incrementAndGet);
            controller.setAboutHandler(aboutCalls::incrementAndGet);
            controller.setSaveHandler(saveCalls::incrementAndGet);
            controller.setCopyLastHandler(copyCalls::incrementAndGet);

            controller.initialize();

            view.clearButton.fire();
            view.checkButton.fire();
            view.settingsButton.fire();
            view.aboutMenuItem.fire();
            view.saveButton.fire();
            view.copyLastButton.fire();
            view.refreshModelsMenuItem.fire();

            verify(session).clear();
            verify(session).checkAvailability();
            verify(session).loadModels();

            assertEquals(1, settingsCalls.get());
            assertEquals(1, aboutCalls.get());
            assertEquals(1, saveCalls.get());
            assertEquals(1, copyCalls.get());
        });
    }

    @Test
    void initializeShouldRefreshPromptAndServerSelectors() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            AppConfig config = mock(AppConfig.class);

            when(config.promptIds()).thenReturn(List.of("default", "custom"));
            when(config.activePromptId()).thenReturn("custom");
            when(config.promptName("default")).thenReturn("Default");
            when(config.promptName("custom")).thenReturn("Custom");

            when(config.serverIds()).thenReturn(List.of("local", "remote"));
            when(config.activeServerId()).thenReturn("remote");
            when(config.serverName("local")).thenReturn("Local");
            when(config.serverName("remote")).thenReturn("Remote");

            ChatToolbarController controller =
                    createController(view, mock(ChatSession.class), config);

            controller.initialize();

            assertEquals(2, view.promptSelector.getItems().size());
            assertEquals(
                    List.of("default", "custom"),
                    view.promptSelector.getItems().stream()
                            .map(PromptItem::id)
                            .toList()
            );
            assertEquals("custom", view.promptSelector.getValue().id());
            assertFalse(view.promptSelector.isDisabled());

            assertEquals(2, view.serverSelector.getItems().size());
            assertEquals(
                    List.of("local", "remote"),
                    view.serverSelector.getItems().stream()
                            .map(ServerItem::id)
                            .toList()
            );
            assertEquals("remote", view.serverSelector.getValue().id());
            assertFalse(view.serverSelector.isDisabled());
        });
    }

    @Test
    void refreshPromptSelectorShouldDisableEmptySelector() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            AppConfig config = emptyConfig();

            ChatToolbarController controller =
                    createController(view, mock(ChatSession.class), config);

            controller.refreshPromptSelector();

            assertTrue(view.promptSelector.getItems().isEmpty());
            assertNull(view.promptSelector.getValue());
            assertTrue(view.promptSelector.isDisabled());
        });
    }

    @Test
    void refreshServerSelectorShouldDisableEmptySelector() throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            AppConfig config = emptyConfig();

            ChatToolbarController controller =
                    createController(view, mock(ChatSession.class), config);

            controller.refreshServerSelector();

            assertTrue(view.serverSelector.getItems().isEmpty());
            assertNull(view.serverSelector.getValue());
            assertTrue(view.serverSelector.isDisabled());
        });
    }

    @Test
    void refreshPromptSelectorShouldLeaveValueNullWhenActivePromptIsMissing()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            AppConfig config = mock(AppConfig.class);

            when(config.promptIds()).thenReturn(List.of("default"));
            when(config.activePromptId()).thenReturn("missing");
            when(config.promptName("default")).thenReturn("Default");

            ChatToolbarController controller =
                    createController(view, mock(ChatSession.class), config);

            controller.refreshPromptSelector();

            assertEquals(1, view.promptSelector.getItems().size());
            assertNull(view.promptSelector.getValue());
            assertFalse(view.promptSelector.isDisabled());
        });
    }

    @Test
    void refreshServerSelectorShouldLeaveValueNullWhenActiveServerIsMissing()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            AppConfig config = mock(AppConfig.class);

            when(config.serverIds()).thenReturn(List.of("local"));
            when(config.activeServerId()).thenReturn("missing");
            when(config.serverName("local")).thenReturn("Local");

            ChatToolbarController controller =
                    createController(view, mock(ChatSession.class), config);

            controller.refreshServerSelector();

            assertEquals(1, view.serverSelector.getItems().size());
            assertNull(view.serverSelector.getValue());
            assertFalse(view.serverSelector.isDisabled());
        });
    }

    @Test
    void promptSelectorShouldSwitchPromptWhenSelectionChanges()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);

            when(config.promptIds()).thenReturn(List.of("first", "second"));
            when(config.activePromptId()).thenReturn("first");
            when(config.promptName("first")).thenReturn("First");
            when(config.promptName("second")).thenReturn("Second");
            when(config.serverIds()).thenReturn(List.of());

            ChatToolbarController controller =
                    createController(view, session, config);

            controller.initialize();

            view.promptSelector.setValue(view.promptSelector.getItems().get(1));
            fireAction(view.promptSelector);

            verify(session).switchPrompt("second");
        });
    }

    @Test
    void promptSelectorShouldNotSwitchWhenSelectionIsNull()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);

            ChatToolbarController controller =
                    createController(view, session, emptyConfig());

            controller.initialize();

            view.promptSelector.setValue(null);
            fireAction(view.promptSelector);

            verify(session, never()).switchPrompt(anyString());
        });
    }

    @Test
    void promptSelectorShouldNotSwitchWhenSelectionIsAlreadyActive()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);

            when(config.promptIds()).thenReturn(List.of("active"));
            when(config.activePromptId()).thenReturn("active");
            when(config.promptName("active")).thenReturn("Active");
            when(config.serverIds()).thenReturn(List.of());

            ChatToolbarController controller =
                    createController(view, session, config);

            controller.initialize();

            fireAction(view.promptSelector);

            verify(session, never()).switchPrompt(anyString());
        });
    }

    @Test
    void serverSelectorShouldSwitchServerWhenSelectionChanges()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);

            when(config.serverIds()).thenReturn(List.of("first", "second"));
            when(config.activeServerId()).thenReturn("first");
            when(config.serverName("first")).thenReturn("First");
            when(config.serverName("second")).thenReturn("Second");
            when(config.promptIds()).thenReturn(List.of());

            ChatToolbarController controller =
                    createController(view, session, config);

            controller.initialize();

            view.serverSelector.setValue(view.serverSelector.getItems().get(1));
            fireAction(view.serverSelector);

            verify(session).switchServer("second");
        });
    }

    @Test
    void serverSelectorShouldNotSwitchWhenSelectionIsNull()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);

            ChatToolbarController controller =
                    createController(view, session, emptyConfig());

            controller.initialize();

            view.serverSelector.setValue(null);
            fireAction(view.serverSelector);

            verify(session, never()).switchServer(anyString());
        });
    }

    @Test
    void serverSelectorShouldNotSwitchWhenSelectionIsAlreadyActive()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);

            when(config.serverIds()).thenReturn(List.of("active"));
            when(config.activeServerId()).thenReturn("active");
            when(config.serverName("active")).thenReturn("Active");
            when(config.promptIds()).thenReturn(List.of());

            ChatToolbarController controller =
                    createController(view, session, config);

            controller.initialize();

            fireAction(view.serverSelector);

            verify(session, never()).switchServer(anyString());
        });
    }

    @Test
    void modelSelectorShouldSwitchModelWhenSelectionChanges()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);

            when(session.currentModel()).thenReturn("first");

            ChatToolbarController controller =
                    createController(view, session, emptyConfig());

            controller.initialize();

            view.modelSelector.setValue("second");
            fireAction(view.modelSelector);

            verify(session).switchModel("second");
        });
    }

    @Test
    void modelSelectorShouldNotSwitchWhenSelectionIsNull()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);

            ChatToolbarController controller =
                    createController(view, session, emptyConfig());

            controller.initialize();

            view.modelSelector.setValue(null);
            fireAction(view.modelSelector);

            verify(session, never()).switchModel(anyString());
        });
    }

    @Test
    void modelSelectorShouldNotSwitchWhenSelectionIsAlreadyActive()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);

            when(session.currentModel()).thenReturn("active");

            ChatToolbarController controller =
                    createController(view, session, emptyConfig());

            controller.initialize();

            view.modelSelector.setValue("active");
            fireAction(view.modelSelector);

            verify(session, never()).switchModel(anyString());
        });
    }

    @Test
    void promptSelectorShouldIgnoreActionDuringRefresh()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);

            when(config.promptIds()).thenReturn(List.of("prompt"));
            when(config.activePromptId()).thenReturn("prompt");
            when(config.promptName("prompt")).thenAnswer(_ -> {
                view.promptSelector.setValue(new PromptItem("prompt", "Prompt"));
                fireAction(view.promptSelector);
                return "Prompt";
            });
            when(config.serverIds()).thenReturn(List.of());

            ChatToolbarController controller =
                    createController(view, session, config);

            controller.initialize();

            verify(session, never()).switchPrompt(anyString());
        });
    }

    @Test
    void serverSelectorShouldIgnoreActionDuringRefresh()
            throws Exception {
        runOnFxThreadAndWait(() -> {
            ChatViewBuilder view = new ChatViewBuilder();
            ChatSession session = mock(ChatSession.class);
            AppConfig config = mock(AppConfig.class);

            when(config.serverIds()).thenReturn(List.of("server"));
            when(config.activeServerId()).thenReturn("server");
            when(config.serverName("server")).thenAnswer(_ -> {
                view.serverSelector.setValue(new ServerItem("server", "Server"));
                fireAction(view.serverSelector);
                return "Server";
            });
            when(config.promptIds()).thenReturn(List.of());

            ChatToolbarController controller =
                    createController(view, session, config);

            controller.initialize();

            verify(session, never()).switchServer(anyString());
        });
    }

    private static ChatToolbarController createController(
            ChatViewBuilder view,
            ChatSession session,
            AppConfig config
    ) {
        return new ChatToolbarController(view, session, config);
    }

    private static AppConfig emptyConfig() {
        AppConfig config = mock(AppConfig.class);

        when(config.promptIds()).thenReturn(List.of());
        when(config.serverIds()).thenReturn(List.of());

        return config;
    }

    private static void fireAction(ComboBox<?> comboBox) {
        comboBox.getOnAction().handle(new ActionEvent());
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
