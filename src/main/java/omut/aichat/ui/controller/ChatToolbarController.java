package omut.aichat.ui.controller;

import omut.aichat.chat.ChatSession;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.ChatViewBuilder;
import omut.aichat.ui.PromptItem;
import omut.aichat.ui.ServerItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Handles toolbar widgets: clear / check / settings / about / save / copy,
 * and the three selectors (prompt, server, model).
 * <p>
 * Selector handlers guard against re-entrance: when {@link #refreshPromptSelector()}
 * or {@link #refreshServerSelector()} calls {@code setValue(...)} programmatically,
 * the corresponding {@code onAction} must not trigger a model switch.
 * <p>
 * Dialog actions (settings / about) are injected via setters to keep this
 * controller free of {@code ChatDialogs} / {@code HostServices} dependencies.
 */
public class ChatToolbarController {

    private final ChatViewBuilder view;
    private final ChatSession session;
    private final AppConfig config;

    private boolean suppressPromptEvent = false;
    private boolean suppressServerEvent = false;

    private Runnable settingsHandler = () -> {};
    private Runnable aboutHandler = () -> {};
    private Runnable saveHandler = () -> {};
    private Runnable copyLastHandler = () -> {};

    public ChatToolbarController(
            ChatViewBuilder view,
            ChatSession session,
            AppConfig config
    ) {
        this.view = Objects.requireNonNull(view);
        this.session = Objects.requireNonNull(session);
        this.config = Objects.requireNonNull(config);
    }

    // --- injected dialog handlers ---

    public void setSettingsHandler(Runnable handler) {
        this.settingsHandler = Objects.requireNonNull(handler);
    }

    public void setAboutHandler(Runnable handler) {
        this.aboutHandler = Objects.requireNonNull(handler);
    }

    public void setSaveHandler(Runnable handler) {
        this.saveHandler = Objects.requireNonNull(handler);
    }

    public void setCopyLastHandler(Runnable handler) {
        this.copyLastHandler = Objects.requireNonNull(handler);
    }

    // --- lifecycle ---

    public void initialize() {
        view.clearButton.setOnAction(_ -> session.clear());
        view.checkButton.setOnAction(_ -> session.checkAvailability());
        view.settingsButton.setOnAction(_ -> settingsHandler.run());
        view.aboutMenuItem.setOnAction(_ -> aboutHandler.run());
        view.saveButton.setOnAction(_ -> saveHandler.run());
        view.copyLastButton.setOnAction(_ -> copyLastHandler.run());
        view.refreshModelsMenuItem.setOnAction(_ -> session.loadModels());

        view.promptSelector.setOnAction(_ -> onPromptChanged());
        view.serverSelector.setOnAction(_ -> onServerChanged());
        view.modelSelector.setOnAction(_ -> onModelChanged());

        refreshPromptSelector();
        refreshServerSelector();
    }

    // --- selectors ---

    public void refreshPromptSelector() {
        suppressPromptEvent = true;
        try {
            List<PromptItem> items = new ArrayList<>();
            String activeId = config.activePromptId();
            PromptItem active = null;
            for (String id : config.promptIds()) {
                PromptItem item = new PromptItem(id, config.promptName(id));
                items.add(item);
                if (id.equals(activeId)) active = item;
            }
            view.promptSelector.getItems().setAll(items);
            view.promptSelector.setValue(active);
            view.promptSelector.setDisable(items.isEmpty());
        } finally {
            suppressPromptEvent = false;
        }
    }

    public void refreshServerSelector() {
        suppressServerEvent = true;
        try {
            List<ServerItem> items = new ArrayList<>();
            String activeId = config.activeServerId();
            ServerItem active = null;
            for (String id : config.serverIds()) {
                ServerItem item = new ServerItem(id, config.serverName(id));
                items.add(item);
                if (id.equals(activeId)) active = item;
            }
            view.serverSelector.getItems().setAll(items);
            view.serverSelector.setValue(active);
            view.serverSelector.setDisable(items.isEmpty());
        } finally {
            suppressServerEvent = false;
        }
    }

    private void onPromptChanged() {
        if (suppressPromptEvent) return;
        PromptItem item = view.promptSelector.getValue();
        if (item == null) return;
        if (item.id().equals(config.activePromptId())) return;
        session.switchPrompt(item.id());
    }

    private void onServerChanged() {
        if (suppressServerEvent) return;
        ServerItem item = view.serverSelector.getValue();
        if (item == null) return;
        if (item.id().equals(config.activeServerId())) return;
        session.switchServer(item.id());
    }

    private void onModelChanged() {
        String selected = view.modelSelector.getValue();
        if (selected != null && !selected.equals(session.currentModel())) {
            session.switchModel(selected);
        }
    }
}
