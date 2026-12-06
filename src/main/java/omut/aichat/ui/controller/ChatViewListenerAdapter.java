package omut.aichat.ui.controller;

import javafx.application.Platform;
import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.ChatListener;
import omut.aichat.chat.NoticeLevel;
import omut.aichat.ui.presenter.ChatPresenter;

import java.util.List;

/**
 * Адаптер между моделью ({@link omut.aichat.chat.ChatSession}) и UI-контроллерами.
 * <p>
 * Изолирует всю «рутину» интерфейса {@link ChatListener} (обертки в
 * {@link Platform#runLater(Runnable)} и делегирование), чтобы
 * {@link ChatViewController} оставался компактным composition root'ом.
 */
public class ChatViewListenerAdapter implements ChatListener {

    private final ChatStatusController statusController;
    private final ChatPresenter presenter;
    private final Runnable onClearedAction;

    public ChatViewListenerAdapter(
            ChatStatusController statusController,
            ChatPresenter presenter,
            Runnable onClearedAction
    ) {
        this.statusController = statusController;
        this.presenter = presenter;
        this.onClearedAction = onClearedAction;
    }

    @Override
    public void onStatusChanged(boolean available) {
        Platform.runLater(() -> statusController.onStatusChanged(available));
    }

    @Override
    public void onModelsLoaded(List<String> models) {
        Platform.runLater(() -> statusController.onModelsLoaded(models));
    }

    @Override
    public void onModelChanged(String modelName) {
        Platform.runLater(() -> statusController.onModelChanged(modelName));
    }

    @Override
    public void onMessage(AIChatMessage message) {
        presenter.onMessage(message);
    }

    @Override
    public void onHistoryChanged() {
        presenter.onHistoryChanged();
    }

    @Override
    public void onThinkingStarted() {
        Platform.runLater(statusController::onThinkingStarted);
    }

    @Override
    public void onThinkingFinished() {
        Platform.runLater(statusController::onThinkingFinished);
    }

    @Override
    public void onNotice(String text, NoticeLevel level) {
        Platform.runLater(() -> statusController.onNotice(text, level));
    }

    @Override
    public void onCleared() {
        presenter.onCleared();
        Platform.runLater(onClearedAction);
    }

    @Override
    public void onResponseTime(long millis) {
        Platform.runLater(() -> statusController.onResponseTime(millis));
    }

    @Override
    public void onRequestCancelled() {
        Platform.runLater(statusController::onRequestCancelled);
    }

    @Override
    public void onTokensPerSecond(double tps) {
        Platform.runLater(() -> statusController.onTokensPerSecond(tps));
    }

    @Override
    public void onToken(String chunk, String fullText) {
        presenter.onToken(chunk, fullText);
    }
}
