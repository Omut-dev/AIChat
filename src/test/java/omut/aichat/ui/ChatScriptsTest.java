package omut.aichat.ui;

import javafx.application.Platform;
import javafx.scene.web.WebEngine;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ChatScriptsTest {

    private WebEngine engine;
    private ChatScripts scripts;

    @BeforeAll
    static void initJavaFx() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException e) {
            Platform.runLater(latch::countDown);
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS),
                "JavaFX Toolkit initialization timed out");
    }

    @BeforeEach
    void setUp() throws Exception {
        FutureTask<WebEngine> task = new FutureTask<>(() -> mock(WebEngine.class));
        Platform.runLater(task);

        engine = task.get(10, TimeUnit.SECONDS);
        scripts = new ChatScripts(engine);
    }

    @Test
    void beginStreaming_shouldCallCorrectJavaScriptFunction() {
        scripts.beginStreaming();

        verify(engine).executeScript("beginStreaming();");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void updateStreamingMessage_shouldCallCorrectJavaScriptFunction() {
        String html = "<p>Hello</p>";

        scripts.updateStreamingMessage(html);

        verify(engine).executeScript(
                "updateStreamingMessage(" + MarkdownRenderer.jsStringLiteral(html) + ");");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void renderTranscript_shouldCallCorrectJavaScriptFunction() {
        String json = "[{\"role\":\"user\",\"content\":\"Hello\"}]";

        scripts.renderTranscript(json);

        verify(engine).executeScript(
                "renderTranscript(" + MarkdownRenderer.jsStringLiteral(json) + ");");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void setBusy_shouldCallCorrectJavaScriptFunction() {
        scripts.setBusy(true);

        verify(engine).executeScript("setBusy(true);");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void setBusy_whenFalse_shouldPassFalseToJavaScript() {
        scripts.setBusy(false);

        verify(engine).executeScript("setBusy(false);");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void scrollIfAtBottom_shouldCallCorrectJavaScriptExpression() {
        scripts.scrollIfAtBottom();

        verify(engine).executeScript("if (isAtBottom()) scrollToBottom();");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void scrollToBottom_shouldCallCorrectJavaScriptFunction() {
        scripts.scrollToBottom();

        verify(engine).executeScript("scrollToBottom();");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void highlightMatches_shouldReturnNumberOfMatches() {
        when(engine.executeScript(
                "highlightMatches(" + MarkdownRenderer.jsStringLiteral("hello") + ");"))
                .thenReturn(3);

        int result = scripts.highlightMatches("hello");

        assertEquals(3, result);
        verify(engine).executeScript(
                "highlightMatches(" + MarkdownRenderer.jsStringLiteral("hello") + ");");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void highlightMatches_whenResultIsNotNumber_shouldReturnZero() {
        when(engine.executeScript(
                "highlightMatches(" + MarkdownRenderer.jsStringLiteral("hello") + ");"))
                .thenReturn("invalid");

        int result = scripts.highlightMatches("hello");

        assertEquals(0, result);
        verify(engine).executeScript(
                "highlightMatches(" + MarkdownRenderer.jsStringLiteral("hello") + ");");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void highlightMatches_whenQueryIsNull_shouldClearHighlightsAndReturnZero() {
        int result = scripts.highlightMatches(null);

        assertEquals(0, result);
        verify(engine).executeScript("clearHighlight();");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void highlightMatches_whenQueryIsBlank_shouldClearHighlightsAndReturnZero() {
        int result = scripts.highlightMatches("   ");

        assertEquals(0, result);
        verify(engine).executeScript("clearHighlight();");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void highlightMatches_whenExecutionFails_shouldReturnZero() {
        String query = "hello";
        String script = "highlightMatches(" + MarkdownRenderer.jsStringLiteral(query) + ");";

        when(engine.executeScript(script))
                .thenThrow(new RuntimeException("JavaScript unavailable"));

        int result = scripts.highlightMatches(query);

        assertEquals(0, result);
        verify(engine).executeScript(script);
        verifyNoMoreInteractions(engine);
    }

    @Test
    void clearHighlight_shouldCallCorrectJavaScriptFunction() {
        scripts.clearHighlight();

        verify(engine).executeScript("clearHighlight();");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void scrollToMatch_whenResultIsTrue_shouldReturnTrue() {
        when(engine.executeScript("scrollToMatch(2);")).thenReturn(true);

        boolean result = scripts.scrollToMatch(2);

        assertTrue(result);
        verify(engine).executeScript("scrollToMatch(2);");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void scrollToMatch_whenResultIsFalse_shouldReturnFalse() {
        when(engine.executeScript("scrollToMatch(2);")).thenReturn(false);

        boolean result = scripts.scrollToMatch(2);

        assertFalse(result);
        verify(engine).executeScript("scrollToMatch(2);");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void scrollToMatch_whenResultIsNotBoolean_shouldReturnFalse() {
        when(engine.executeScript("scrollToMatch(2);")).thenReturn("invalid");

        boolean result = scripts.scrollToMatch(2);

        assertFalse(result);
        verify(engine).executeScript("scrollToMatch(2);");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void scrollToMatch_whenExecutionFails_shouldReturnFalse() {
        when(engine.executeScript("scrollToMatch(2);"))
                .thenThrow(new RuntimeException("JavaScript unavailable"));

        boolean result = scripts.scrollToMatch(2);

        assertFalse(result);
        verify(engine).executeScript("scrollToMatch(2);");
        verifyNoMoreInteractions(engine);
    }

    @Test
    void executeScript_whenExecutionFails_shouldSwallowException() {
        doThrow(new RuntimeException("JavaScript unavailable"))
                .when(engine).executeScript("beginStreaming();");

        scripts.beginStreaming();

        verify(engine).executeScript("beginStreaming();");
        verifyNoMoreInteractions(engine);
    }
}