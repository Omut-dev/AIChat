package omut.aichat.ui;

import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.RadioMenuItem;
import javafx.stage.Window;
import netscape.javascript.JSObject;
import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.controller.ChatClipboardController;
import omut.aichat.ui.controller.ChatSearchController;
import omut.aichat.ui.controller.ChatSettingsController;
import omut.aichat.ui.controller.ChatViewController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public class ChatView {

    private static final Logger log = LoggerFactory.getLogger(ChatView.class);

    private final ChatSession session;
    private final ChatViewBuilder view = new ChatViewBuilder();
    private final ChatJsBridge jsBridge;
    private final ChatSearch search;
    private final ChatSearchController searchController;
    private final ChatViewController controller;

    public ChatView(ChatSession session, AppConfig config, HostServices hostServices) {
        this.session = session;
        this.jsBridge = new ChatJsBridge(session, this::openEditDialog);

        AssetLoader assets = new AssetLoader();
        MarkdownRenderer markdown = new MarkdownRenderer();
        TranscriptJson transcriptJson = new TranscriptJson(markdown);
        ChatScripts scripts = new ChatScripts(view.chatView.getEngine());

        this.search = new ChatSearch(scripts, (total, current) -> {
            boolean has = total > 0;
            view.searchPrevButton.setDisable(!has);
            view.searchNextButton.setDisable(!has);
            view.searchCounter.setText(total == 0 ? "" : (current + 1) + " of " + total);
        });
        this.searchController = new ChatSearchController(view, search);

        Map<Theme, RadioMenuItem> themeItems = Map.of(
                Theme.NORD_LIGHT, view.nordLightItem,
                Theme.NORD_DARK, view.nordDarkItem,
                Theme.PRIMER_LIGHT, view.primerLightItem,
                Theme.PRIMER_DARK, view.primerDarkItem
        );

        this.controller = new ChatViewController(
                view, session, config, scripts,
                view.chatView.getEngine(),
                assets, markdown, transcriptJson,
                this::window,
                session::clear,
                this::registerJsBridge,
                () -> search.reapplySearchIfActive(view.searchField.getText()),
                themeItems
        );

        ChatClipboardController clipboardController = new ChatClipboardController(
                session,
                controller.status(),
                ChatClipboardController::copyToSystemClipboard
        );

        ChatSettingsController settingsController = new ChatSettingsController(
                session,
                config,
                hostServices,
                this::window,
                controller.toolbar()
        );

        ChatExport chatExport = new ChatExport(
                session,
                this::window,
                ChatExport::chooseSaveFile,
                text -> controller.status().showSuccess(text),
                text -> controller.status().showError(text)
        );

        settingsController.initialize();
        controller.toolbar().setSaveHandler(chatExport::onSave);
        controller.toolbar().setCopyLastHandler(clipboardController::copyLast);
    }

    public Parent build() {
        Parent root = controller.build();

        view.exitMenuItem.setOnAction(_ -> Platform.exit());
        searchController.initialize();

        Platform.runLater(session::checkAvailability);
        return root;
    }

    public void focusInput() {
        view.inputField.requestFocus();
    }

    private String openEditDialog(String messageId) {
        AIChatMessage message = findMessageById(messageId);
        return message == null
                ? null
                : ChatDialogs.editMessage(window(), message.text());
    }

    private AIChatMessage findMessageById(String messageId) {
        for (AIChatMessage message : session.getHistory()) {
            if (message.id().equals(messageId)) {
                return message;
            }
        }
        return null;
    }

    private Window window() {
        return view.chatView.getScene().getWindow();
    }

    @SuppressWarnings("removal")
    private void registerJsBridge() {
        try {
            JSObject window = (JSObject) view.chatView.getEngine().executeScript("window");
            window.setMember("javaBridge", jsBridge);
        } catch (Exception e) {
            log.warn("Failed to register JS bridge: {}", e.getMessage());
        }
    }
}
