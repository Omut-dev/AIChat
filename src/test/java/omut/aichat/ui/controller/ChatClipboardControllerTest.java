package omut.aichat.ui.controller;

import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.ChatSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Consumer;

import static org.mockito.Mockito.*;

class ChatClipboardControllerTest {

    private ChatSession session;
    private ChatStatusController statusController;
    private Consumer<String> clipboardWriter;
    private ChatClipboardController controller;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        session = mock(ChatSession.class);
        statusController = mock(ChatStatusController.class);
        clipboardWriter = mock(Consumer.class);

        controller = new ChatClipboardController(
                session,
                statusController,
                clipboardWriter
        );
    }

    @Test
    void copyLastShouldShowInfoWhenHistoryIsEmpty() {
        when(session.getHistory()).thenReturn(List.of());

        controller.copyLast();

        verify(statusController).showInfo("Nothing to copy");
        verifyNoInteractions(clipboardWriter);
        verify(statusController, never()).showSuccess(anyString());
    }

    @Test
    void copyLastShouldCopyLastAssistantMessage() {
        AIChatMessage firstAssistant = message(
                AIChatMessage.Role.ASSISTANT,
                "First response"
        );
        AIChatMessage user = message(
                AIChatMessage.Role.USER,
                "User message"
        );
        AIChatMessage lastAssistant = message(
                AIChatMessage.Role.ASSISTANT,
                "Last response"
        );

        when(session.getHistory()).thenReturn(
                List.of(firstAssistant, user, lastAssistant)
        );

        controller.copyLast();

        verify(clipboardWriter).accept("Last response");
        verify(statusController).showSuccess("Copied last response");
        verify(statusController, never()).showInfo(anyString());
    }

    @Test
    void copyLastShouldSkipUserMessagesAtEndOfHistory() {
        AIChatMessage assistant = message(
                AIChatMessage.Role.ASSISTANT,
                "Assistant response"
        );
        AIChatMessage user = message(
                AIChatMessage.Role.USER,
                "Latest user message"
        );

        when(session.getHistory()).thenReturn(List.of(assistant, user));

        controller.copyLast();

        verify(clipboardWriter).accept("Assistant response");
        verify(statusController).showSuccess("Copied last response");
    }

    @Test
    void copyLastShouldStripMarkdown() {
        AIChatMessage assistant = message(
                AIChatMessage.Role.ASSISTANT,
                "**Bold text**"
        );

        when(session.getHistory()).thenReturn(List.of(assistant));

        controller.copyLast();

        verify(clipboardWriter).accept("Bold text");
    }

    @Test
    void copyLastShouldNotShowSuccessWhenClipboardWriteFails() {
        AIChatMessage assistant = message(
                AIChatMessage.Role.ASSISTANT,
                "Response"
        );

        when(session.getHistory()).thenReturn(List.of(assistant));
        doThrow(new IllegalStateException("Clipboard unavailable"))
                .when(clipboardWriter).accept(anyString());

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class,
                () -> controller.copyLast()
        );

        verify(statusController, never()).showSuccess(anyString());
    }

    private AIChatMessage message(
            AIChatMessage.Role role,
            String text
    ) {
        AIChatMessage message = mock(AIChatMessage.class);
        when(message.role()).thenReturn(role);
        when(message.text()).thenReturn(text);
        return message;
    }
}
