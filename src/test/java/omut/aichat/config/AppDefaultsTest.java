package omut.aichat.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppDefaultsTest {

    @Test
    void bundledPropertiesAreLoaded() {
        AppDefaults defaults = new AppDefaults();

        assertEquals("http://127.0.0.1:11434", defaults.baseUrl());
        assertEquals("qwen2.5:7b", defaults.model());
        assertEquals(5, defaults.requestTimeoutMinutes());
        assertEquals(0.5, defaults.temperature());
        assertEquals("AIChat - Local Offline LLM", defaults.windowTitle());
        assertEquals(640, defaults.windowWidth());
        assertEquals(540, defaults.windowHeight());
        assertEquals(
                "Ты — локальный офлайн-ассистент. Отвечай кратко, по делу, на русском языке. Не выдумывай факты о себе.",
                defaults.systemPrompt()
        );
        assertEquals(20, defaults.historyMaxMessages());
        assertEquals(100_000, defaults.attachMaxChars());
        assertEquals("/highlight/highlight.min.js", defaults.highlightJsPath());
        assertEquals("/templates/chat.html", defaults.chatTemplatePath());
        assertEquals("/css/application.css", defaults.applicationCssPath());
        assertEquals("/css/chat.css", defaults.chatCssPath());
        assertEquals("/templates/chat.js", defaults.chatJsPath());
        assertEquals("NordLight", defaults.theme());
    }

    @Test
    void missingPropertiesFileUsesHardcodedDefaults() {
        AppDefaults defaults = new AppDefaults("/missing-application.properties");

        assertEquals("http://127.0.0.1:11434", defaults.baseUrl());
        assertEquals("qwen2.5:7b", defaults.model());
        assertEquals(5, defaults.requestTimeoutMinutes());
        assertEquals(0.5, defaults.temperature());
        assertEquals("AIChat - Local Offline LLM", defaults.windowTitle());
        assertEquals(640, defaults.windowWidth());
        assertEquals(540, defaults.windowHeight());
        assertEquals("", defaults.systemPrompt());
        assertEquals(20, defaults.historyMaxMessages());
        assertEquals(100_000, defaults.attachMaxChars());
        assertEquals("/highlight/highlight.min.js", defaults.highlightJsPath());
        assertEquals("/templates/chat.html", defaults.chatTemplatePath());
        assertEquals("/css/application.css", defaults.applicationCssPath());
        assertEquals("/css/chat.css", defaults.chatCssPath());
        assertEquals("/templates/chat.js", defaults.chatJsPath());
        assertEquals("NordLight", defaults.theme());
    }

    @Test
    void invalidDoubleAndIntegersUseHardcodedDefaults() {
        AppDefaults defaults = new AppDefaults("/app-defaults-invalid.properties");

        assertEquals(0.5, defaults.temperature());
        assertEquals(5, defaults.requestTimeoutMinutes());
        assertEquals(640, defaults.windowWidth());
        assertEquals(540, defaults.windowHeight());
        assertEquals(20, defaults.historyMaxMessages());
        assertEquals(100_000, defaults.attachMaxChars());
    }
}
