package omut.aichat.ui.controller;

import omut.aichat.chat.ChatSession;
import omut.aichat.chat.NoticeLevel;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.ChatScripts;
import omut.aichat.ui.ChatViewBuilder;
import omut.aichat.utils.TimeFormat;
import omut.aichat.utils.UrlParser;

import java.util.List;
import java.util.Locale;

public class ChatStatusController {

    private final ChatViewBuilder view;
    private final ChatSession session;
    private final AppConfig config;
    private final ChatScripts scripts;

    private final ChatNoticeController notice;
    private final ChatControlsController controls;

    private boolean busy;
    private boolean llmAvailable;

    public ChatStatusController(
            ChatViewBuilder view,
            ChatSession session,
            AppConfig config,
            ChatScripts scripts
    ) {
        this.view = view;
        this.session = session;
        this.config = config;
        this.scripts = scripts;
        this.notice = new ChatNoticeController(view);
        this.controls = new ChatControlsController(view, session);
    }

    public void onStatusChanged(boolean available) {
        llmAvailable = available;

        if (available) {
            view.statusLabel.setText(
                    "Status: Ollama is available (" + hostLabel()
                            + ")  |  Model: " + session.currentModel());
            setStatusStyle(true);
            if (view.modelSelector.getItems().isEmpty()) session.loadModels();
        } else {
            view.statusLabel.setText("Status: Ollama is NOT available (" + hostLabel() + ")");
            setStatusStyle(false);
        }
        controls.update(busy, llmAvailable);
    }

    public void onModelsLoaded(List<String> models) {
        view.modelSelector.getItems().setAll(models);
        if (!models.isEmpty()) view.modelSelector.setValue(session.currentModel());
        controls.update(busy, llmAvailable);
    }

    public void onModelChanged(String modelName) {
        view.statusLabel.setText(
                "Status: Ollama is available (" + hostLabel() + ")  |  Model: " + modelName);
        setStatusStyle(true);
    }

    public void onThinkingStarted() {
        busy = true;
        view.typingLabel.setText("AI is thinking...");
        view.stopButton.setDisable(false);
        controls.update(busy, llmAvailable);
        scripts.beginStreaming();
        scripts.setBusy(true);
    }

    public void onThinkingFinished() {
        busy = false;
        view.typingLabel.setText("");
        view.stopButton.setDisable(true);
        controls.update(busy, llmAvailable);
        view.inputField.requestFocus();
        scripts.setBusy(false);
    }

    public void onRequestCancelled() {
        busy = false;
        view.typingLabel.setText("");
        view.stopButton.setDisable(true);
        controls.update(busy, llmAvailable);
        view.inputField.requestFocus();
        scripts.setBusy(false);
    }

    public void onResponseTime(long millis) {
        view.lastResponseLabel.setText("Last: " + TimeFormat.shortDuration(millis));
    }

    public void onTokensPerSecond(double tps) {
        view.speedLabel.setText(tps > 0 ? String.format(Locale.US, "%.1f tok/s", tps) : "");
    }

    public void onNotice(String text, NoticeLevel level) { notice.onNotice(text, level); }
    public void showInfo(String text) { notice.showInfo(text); }
    public void showSuccess(String text) { notice.showSuccess(text); }
    public void showError(String text) { notice.showError(text); }
    public void clearNotice() { notice.clear(); }

    public boolean isBusy() { return busy; }

    public void updateControls() { controls.update(busy, llmAvailable); }

    private void setStatusStyle(boolean available) {
        view.statusLabel.getStyleClass().removeAll(
                "status-available", "status-unavailable", "status-unknown");
        view.statusLabel.getStyleClass().add(
                available ? "status-available" : "status-unavailable");
    }

    private String hostLabel() {
        String id = config.activeServerId();
        String name = config.serverName(id);
        String url = config.serverBaseUrl(id);
        if (url == null || url.isBlank()) return name + ", unknown";
        return name + ", " + UrlParser.host(url);
    }
}
