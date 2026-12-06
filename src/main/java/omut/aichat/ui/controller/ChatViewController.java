package omut.aichat.ui.controller;

import javafx.concurrent.Worker;
import javafx.scene.Parent;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.web.WebEngine;
import javafx.stage.Window;
import omut.aichat.chat.ChatListener;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.AssetLoader;
import omut.aichat.ui.ChatScripts;
import omut.aichat.ui.ChatViewBuilder;
import omut.aichat.ui.MarkdownRenderer;
import omut.aichat.ui.Theme;
import omut.aichat.ui.TranscriptJson;
import omut.aichat.ui.presenter.ChatPresenter;

import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public class ChatViewController {

    private final ChatViewBuilder view;
    private final ChatSession session;
    private final ChatStatusController statusController;
    private final ChatInputController inputController;
    private final ChatHotkeyController hotkeyController;
    private final ChatToolbarController toolbarController;
    private final ChatThemeController themeController;
    private final ChatPresenter presenter;

    public ChatViewController(
            ChatViewBuilder view,
            ChatSession session,
            AppConfig config,
            ChatScripts scripts,
            WebEngine engine,
            AssetLoader assets,
            MarkdownRenderer markdown,
            TranscriptJson transcriptJson,
            Supplier<Window> windowSupplier,
            Runnable clearAction,
            Runnable registerBridgeAction,
            Runnable afterRender,
            Map<Theme, RadioMenuItem> themeItems
    ) {
        this.view = Objects.requireNonNull(view);
        this.session = Objects.requireNonNull(session);

        this.presenter = new ChatPresenter(
                session, config, scripts, Objects.requireNonNull(engine),
                assets, markdown, transcriptJson,
                Objects.requireNonNull(registerBridgeAction),
                Objects.requireNonNull(afterRender)
        );

        this.statusController = new ChatStatusController(view, session, config, scripts);
        this.inputController = new ChatInputController(view, session, statusController, windowSupplier);
        this.hotkeyController = new ChatHotkeyController(view, clearAction);
        this.toolbarController = new ChatToolbarController(view, session, config);
        this.themeController = new ChatThemeController(config, view.themeGroup, themeItems, presenter::reloadTemplate);
    }

    public Parent build() {
        Parent root = view.build();
        inputController.initialize();
        toolbarController.initialize();
        themeController.initialize();
        hotkeyController.install(root);

        presenter.reloadTemplate();

        view.chatView.getEngine().getLoadWorker().stateProperty().addListener(
                (_, _, newState) -> {
                    if (newState == Worker.State.SUCCEEDED) {
                        presenter.onWebViewLoaded();
                    }
                });

        ChatListener listener = new ChatViewListenerAdapter(
                statusController,
                presenter,
                statusController::clearNotice
        );
        session.addListener(listener);

        return root;
    }

    public ChatStatusController status() { return statusController; }
    public ChatInputController input() { return inputController; }
    public ChatToolbarController toolbar() { return toolbarController; }
}
