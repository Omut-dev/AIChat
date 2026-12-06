package omut.aichat.ui.controller;

import javafx.animation.PauseTransition;
import javafx.util.Duration;
import omut.aichat.chat.NoticeLevel;
import omut.aichat.ui.ChatViewBuilder;

public class ChatNoticeController {
    private final ChatViewBuilder view;
    private PauseTransition noticeTimer;

    public ChatNoticeController(ChatViewBuilder view) {
        this.view = view;
    }

    public void onNotice(String text, NoticeLevel level) {
        String cssClass = switch (level) {
            case INFO -> "notice-info";
            case SUCCESS -> "notice-success";
            case ERROR -> "notice-error";
        };
        showNotice(text, cssClass);
    }

    public void showInfo(String text) { showNotice(text, "notice-info"); }
    public void showSuccess(String text) { showNotice(text, "notice-success"); }
    public void showError(String text) { showNotice(text, "notice-error"); }

    public void clear() {
        if (noticeTimer != null) {
            noticeTimer.stop();
            noticeTimer = null;
        }
        view.noticeLabel.setText("");
    }

    private void showNotice(String text, String styleClass) {
        view.noticeLabel.setText(text);
        view.noticeLabel.getStyleClass().removeAll("notice-info", "notice-success", "notice-error");
        view.noticeLabel.getStyleClass().add(styleClass);

        if (noticeTimer != null) noticeTimer.stop();
        noticeTimer = new PauseTransition(Duration.seconds(3));
        noticeTimer.setOnFinished(_ -> view.noticeLabel.setText(""));
        noticeTimer.play();
    }
}
