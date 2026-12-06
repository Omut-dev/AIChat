package omut.aichat.ui.controller;

import javafx.scene.input.KeyCode;
import omut.aichat.ui.ChatSearch;
import omut.aichat.ui.ChatViewBuilder;

public class ChatSearchController {

    private final ChatViewBuilder view;
    private final ChatSearch search;

    public ChatSearchController(
            ChatViewBuilder view,
            ChatSearch search
    ) {
        this.view = view;
        this.search = search;
    }

    public void initialize() {
        view.searchField.textProperty().addListener(
                (_, _, newText) -> search.onSearchQueryChanged(newText));

        view.searchField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                if (event.isShiftDown()) {
                    search.onSearchPrev();
                } else {
                    search.onSearchNext();
                }
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE) {
                view.searchField.clear();
                view.inputField.requestFocus();
                event.consume();
            }
        });

        view.searchPrevButton.setOnAction(_ -> search.onSearchPrev());
        view.searchNextButton.setOnAction(_ -> search.onSearchNext());
    }
}
