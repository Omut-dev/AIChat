package omut.aichat.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ChatScriptsTest {

    private Function<String, Object> scriptExecutor;
    private ChatScripts scripts;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        scriptExecutor = mock(Function.class);
        scripts = new ChatScripts(scriptExecutor);
    }

    @Test
    void beginStreaming_shouldCallCorrectJavaScriptFunction() {
        scripts.beginStreaming();

        verify(scriptExecutor).apply("beginStreaming();");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void updateStreamingMessage_shouldCallCorrectJavaScriptFunction() {
        String html = "<p>Hello</p>";

        scripts.updateStreamingMessage(html);

        verify(scriptExecutor).apply(
                "updateStreamingMessage(" + MarkdownRenderer.jsStringLiteral(html) + ");");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void renderTranscript_shouldCallCorrectJavaScriptFunction() {
        String json = "[{\"role\":\"user\",\"content\":\"Hello\"}]";

        scripts.renderTranscript(json);

        verify(scriptExecutor).apply(
                "renderTranscript(" + MarkdownRenderer.jsStringLiteral(json) + ");");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void setBusy_shouldCallCorrectJavaScriptFunction() {
        scripts.setBusy(true);

        verify(scriptExecutor).apply("setBusy(true);");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void setBusy_whenFalse_shouldPassFalseToJavaScript() {
        scripts.setBusy(false);

        verify(scriptExecutor).apply("setBusy(false);");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void scrollIfAtBottom_shouldCallCorrectJavaScriptExpression() {
        scripts.scrollIfAtBottom();

        verify(scriptExecutor).apply("if (isAtBottom()) scrollToBottom();");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void scrollToBottom_shouldCallCorrectJavaScriptFunction() {
        scripts.scrollToBottom();

        verify(scriptExecutor).apply("scrollToBottom();");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void highlightMatches_shouldReturnNumberOfMatches() {
        String script = "highlightMatches(" + MarkdownRenderer.jsStringLiteral("hello") + ");";
        when(scriptExecutor.apply(script)).thenReturn(3);

        int result = scripts.highlightMatches("hello");

        assertEquals(3, result);
        verify(scriptExecutor).apply(script);
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void highlightMatches_whenResultIsNotNumber_shouldReturnZero() {
        String script = "highlightMatches(" + MarkdownRenderer.jsStringLiteral("hello") + ");";
        when(scriptExecutor.apply(script)).thenReturn("invalid");

        int result = scripts.highlightMatches("hello");

        assertEquals(0, result);
        verify(scriptExecutor).apply(script);
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void highlightMatches_whenQueryIsNull_shouldClearHighlightsAndReturnZero() {
        int result = scripts.highlightMatches(null);

        assertEquals(0, result);
        verify(scriptExecutor).apply("clearHighlight();");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void highlightMatches_whenQueryIsBlank_shouldClearHighlightsAndReturnZero() {
        int result = scripts.highlightMatches("   ");

        assertEquals(0, result);
        verify(scriptExecutor).apply("clearHighlight();");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void highlightMatches_whenExecutionFails_shouldReturnZero() {
        String query = "hello";
        String script = "highlightMatches(" + MarkdownRenderer.jsStringLiteral(query) + ");";

        when(scriptExecutor.apply(script))
                .thenThrow(new RuntimeException("JavaScript unavailable"));

        int result = scripts.highlightMatches(query);

        assertEquals(0, result);
        verify(scriptExecutor).apply(script);
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void clearHighlight_shouldCallCorrectJavaScriptFunction() {
        scripts.clearHighlight();

        verify(scriptExecutor).apply("clearHighlight();");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void scrollToMatch_whenResultIsTrue_shouldReturnTrue() {
        when(scriptExecutor.apply("scrollToMatch(2);")).thenReturn(true);

        boolean result = scripts.scrollToMatch(2);

        assertTrue(result);
        verify(scriptExecutor).apply("scrollToMatch(2);");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void scrollToMatch_whenResultIsFalse_shouldReturnFalse() {
        when(scriptExecutor.apply("scrollToMatch(2);")).thenReturn(false);

        boolean result = scripts.scrollToMatch(2);

        assertFalse(result);
        verify(scriptExecutor).apply("scrollToMatch(2);");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void scrollToMatch_whenResultIsNotBoolean_shouldReturnFalse() {
        when(scriptExecutor.apply("scrollToMatch(2);")).thenReturn("invalid");

        boolean result = scripts.scrollToMatch(2);

        assertFalse(result);
        verify(scriptExecutor).apply("scrollToMatch(2);");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void scrollToMatch_whenExecutionFails_shouldReturnFalse() {
        when(scriptExecutor.apply("scrollToMatch(2);"))
                .thenThrow(new RuntimeException("JavaScript unavailable"));

        boolean result = scripts.scrollToMatch(2);

        assertFalse(result);
        verify(scriptExecutor).apply("scrollToMatch(2);");
        verifyNoMoreInteractions(scriptExecutor);
    }

    @Test
    void executeScript_whenExecutionFails_shouldSwallowException() {
        doThrow(new RuntimeException("JavaScript unavailable"))
                .when(scriptExecutor).apply("beginStreaming();");

        scripts.beginStreaming();

        verify(scriptExecutor).apply("beginStreaming();");
        verifyNoMoreInteractions(scriptExecutor);
    }
}
