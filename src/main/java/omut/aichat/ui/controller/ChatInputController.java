package omut.aichat.ui.controller;

import javafx.stage.FileChooser;
import javafx.stage.Window;
import omut.aichat.chat.ChatSession;
import omut.aichat.ui.ChatViewBuilder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Supplier;

public class ChatInputController {

    private final ChatViewBuilder view;
    private final ChatSession session;
    private final ChatStatusController statusController;
    private final Supplier<Window> windowSupplier;

    public ChatInputController(
            ChatViewBuilder view,
            ChatSession session,
            ChatStatusController statusController,
            Supplier<Window> windowSupplier
    ) {
        this.view = view;
        this.session = session;
        this.statusController = statusController;
        this.windowSupplier = windowSupplier;
    }

    public void initialize() {
        view.attachButton.setOnAction(_ -> onAttach());
        view.sendButton.setOnAction(_ -> onSend());
        view.inputField.setOnAction(_ -> onSend());
        view.stopButton.setOnAction(_ -> session.cancelCurrentRequest());
        view.regenerateButton.setOnAction(_ -> session.regenerateLast());
    }

    private void onSend() {
        String text = view.inputField.getText();

        if (text == null || text.isBlank()) {
            return;
        }

        if (statusController.isBusy()) {
            return;
        }

        session.send(text);
        view.inputField.clear();
    }

    private void onAttach() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Attach file");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter(
                        "Text files",
                        "*.txt", "*.md", "*.json", "*.xml", "*.yaml", "*.yml"
                ),
                new FileChooser.ExtensionFilter(
                        "Code files",
                        "*.java", "*.kt", "*.py", "*.js", "*.ts",
                        "*.cpp", "*.c", "*.h"
                ),
                new FileChooser.ExtensionFilter("All files", "*.*")
        );

        File file = chooser.showOpenDialog(windowSupplier.get());

        if (file == null) {
            return;
        }

        try {
            String content = Files.readString(
                    file.toPath(),
                    StandardCharsets.UTF_8
            );
            session.attachFile(file.getName(), content);
        } catch (IOException e) {
            statusController.showError("Attach failed: " + e.getMessage());
        }
    }
}
