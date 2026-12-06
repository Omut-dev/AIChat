package omut.aichat.ui.controller;

import javafx.scene.Parent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import omut.aichat.ui.ChatViewBuilder;

import java.util.Objects;

public class ChatHotkeyController {

    private final ChatViewBuilder view;
    private final Runnable clearAction;

    private final javafx.event.EventHandler<KeyEvent> keyHandler = this::handleKeyEvent;

    public ChatHotkeyController(
            ChatViewBuilder view,
            Runnable clearAction
    ) {
        this.view = Objects.requireNonNull(view);
        this.clearAction = Objects.requireNonNull(clearAction);
    }

    public void install(Parent root) {
        Objects.requireNonNull(root);
        root.addEventFilter(KeyEvent.KEY_PRESSED, keyHandler);
    }

    private void handleKeyEvent(KeyEvent event) {
        if (event.isControlDown() && event.getCode() == KeyCode.L) {
            clearAction.run();
            event.consume();
        } else if (event.isControlDown() && event.getCode() == KeyCode.K) {
            view.modelSelector.requestFocus();
            event.consume();
        } else if (event.getCode() == KeyCode.ESCAPE) {
            view.inputField.requestFocus();
            event.consume();
        }
    }
}
