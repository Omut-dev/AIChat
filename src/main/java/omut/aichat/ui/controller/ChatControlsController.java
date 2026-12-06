package omut.aichat.ui.controller;

import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.ChatSession;
import omut.aichat.ui.ChatViewBuilder;

public class ChatControlsController {
    private final ChatViewBuilder view;
    private final ChatSession session;

    public ChatControlsController(ChatViewBuilder view, ChatSession session) {
        this.view = view;
        this.session = session;
    }

    public void update(boolean busy, boolean llmAvailable) {
        boolean locked = busy || !llmAvailable;
        boolean hasAssistant = hasAssistantMessage();

        view.inputField.setDisable(locked);
        view.attachButton.setDisable(locked);
        view.sendButton.setDisable(locked);
        view.clearButton.setDisable(busy);
        view.saveButton.setDisable(busy);
        view.copyLastButton.setDisable(!hasAssistant);
        view.regenerateButton.setDisable(locked || !hasAssistant);
        view.modelSelector.setDisable(locked || view.modelSelector.getItems().isEmpty());
        view.serverSelector.setDisable(busy || view.serverSelector.getItems().isEmpty());
        view.promptSelector.setDisable(busy || view.promptSelector.getItems().isEmpty());
    }

    private boolean hasAssistantMessage() {
        for (AIChatMessage m : session.getHistory()) {
            if (m.role() == AIChatMessage.Role.ASSISTANT) return true;
        }
        return false;
    }
}
