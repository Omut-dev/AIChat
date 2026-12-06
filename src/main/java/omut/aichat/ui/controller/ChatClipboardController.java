package omut.aichat.ui.controller;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.ChatSession;
import omut.aichat.ui.MarkdownRenderer;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class ChatClipboardController {

    private final ChatSession session;
    private final ChatStatusController statusController;
    private final Consumer<String> clipboardWriter;

    public ChatClipboardController(
            ChatSession session,
            ChatStatusController statusController,
            Consumer<String> clipboardWriter
    ) {
        this.session = Objects.requireNonNull(session);
        this.statusController = Objects.requireNonNull(statusController);
        this.clipboardWriter = Objects.requireNonNull(clipboardWriter);
    }

    public void copyLast() {
        AIChatMessage last = lastAssistantMessage();
        if (last == null) {
            statusController.showInfo("Nothing to copy");
            return;
        }

        clipboardWriter.accept(MarkdownRenderer.stripMarkdown(last.text()));
        statusController.showSuccess("Copied last response");
    }

    private AIChatMessage lastAssistantMessage() {
        List<AIChatMessage> history = session.getHistory();
        for (int i = history.size() - 1; i >= 0; i--) {
            AIChatMessage message = history.get(i);
            if (message.role() == AIChatMessage.Role.ASSISTANT) {
                return message;
            }
        }
        return null;
    }

    public static void copyToSystemClipboard(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }
}
