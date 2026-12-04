package omut.aichat.ui;

import omut.aichat.config.AppConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssetLoaderTest {

    private AssetLoader assetLoader;
    private AppConfig config;

    @BeforeEach
    void setUp() {
        assetLoader = new AssetLoader();
        config = mock(AppConfig.class);

        when(config.chatCssPath()).thenReturn("/css/chat.css");
        when(config.highlightJsPath()).thenReturn("/highlight/highlight.min.js");
        when(config.chatJsPath()).thenReturn("/templates/chat.js");
        when(config.chatTemplatePath()).thenReturn("/templates/chat.html");
    }

    @Test
    void wrapInHtml_shouldCombineCssJsAndBodyForLightTheme() {
        String body = "<div>Test message</div>";

        String html = assetLoader.wrapInHtml(body, Theme.NORD_LIGHT, config);

        String highlightCss = HtmlTemplate.readResource("/highlight/github.min.css");
        String chatCss = HtmlTemplate.readResource("/css/chat.css");
        String highlightJs = HtmlTemplate.readResource("/highlight/highlight.min.js");
        String chatJs = HtmlTemplate.readResource("/templates/chat.js");

        String expected = new HtmlTemplate("/templates/chat.html").render(
                highlightCss + "\n" + chatCss,
                highlightJs + "\n" + chatJs,
                "theme-light",
                body
        );

        assertEquals(expected, html);
        assertTrue(html.contains("class=\"theme-light\""));
        assertTrue(html.contains(body));

        assertTrue(
                html.indexOf(highlightCss) < html.indexOf(chatCss),
                "Highlight CSS should precede chat CSS"
        );
        assertTrue(
                html.indexOf(highlightJs) < html.indexOf(chatJs),
                "Highlight JS should precede chat JS"
        );
    }

    @Test
    void wrapInHtml_shouldUseDarkThemeAssetsAndBodyClass() {
        String body = "<div>Dark theme message</div>";

        String html = assetLoader.wrapInHtml(body, Theme.NORD_DARK, config);

        String highlightCss = HtmlTemplate.readResource("/highlight/github-dark.min.css");
        String chatCss = HtmlTemplate.readResource("/css/chat.css");

        assertTrue(html.contains("class=\"theme-dark\""));
        assertTrue(html.contains(body));
        assertTrue(html.contains(highlightCss));
        assertTrue(html.contains(chatCss));

        assertTrue(
                html.indexOf(highlightCss) < html.indexOf(chatCss),
                "Highlight CSS should precede chat CSS"
        );
    }

    @Test
    void template_shouldReturnSameInstanceForSamePath() {
        HtmlTemplate first = assetLoader.template("/templates/chat.html");
        HtmlTemplate second = assetLoader.template("/templates/chat.html");

        assertSame(first, second);
    }

    @Test
    void asset_shouldReturnSameInstanceForSamePath() {
        String first = assetLoader.asset("/css/chat.css");
        String second = assetLoader.asset("/css/chat.css");

        assertSame(first, second);
    }

    @Test
    void asset_shouldReturnDifferentInstancesForDifferentPaths() {
        String first = assetLoader.asset("/css/chat.css");
        String second = assetLoader.asset("/css/application.css");

        assertNotSame(first, second);
    }
}
