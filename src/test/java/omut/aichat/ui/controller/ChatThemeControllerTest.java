package omut.aichat.ui.controller;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleGroup;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.Theme;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatThemeControllerTest {

    private AppConfig config;
    private ToggleGroup themeGroup;
    private Map<Theme, RadioMenuItem> themeItems;
    private Runnable reloadTemplate;
    private ChatThemeController controller;

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);

        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ignored) {
            latch.countDown();
        }

        assertTrue(latch.await(5, TimeUnit.SECONDS),
                "JavaFX platform failed to start");
    }

    @BeforeEach
    void setUp() throws Exception {
        runOnFxThread(() -> {
            config = mock(AppConfig.class);
            themeGroup = new ToggleGroup();
            themeItems = new EnumMap<>(Theme.class);
            reloadTemplate = mock(Runnable.class);

            for (Theme theme : Theme.values()) {
                RadioMenuItem item = new RadioMenuItem(theme.id());
                item.setToggleGroup(themeGroup);
                themeItems.put(theme, item);
            }

            when(config.theme()).thenReturn(Theme.NORD_LIGHT.id());

            controller = new ChatThemeController(
                    config,
                    themeGroup,
                    themeItems,
                    reloadTemplate
            );
        });
    }

    @Test
    void initializeShouldSetUserDataForEveryThemeItem() throws Exception {
        runOnFxThread(() -> controller.initialize());

        runOnFxThread(() -> {
            for (Theme theme : Theme.values()) {
                assertEquals(
                        theme.id(),
                        themeItems.get(theme).getUserData()
                );
            }
        });
    }

    @Test
    void initializeShouldSelectCurrentTheme() throws Exception {
        when(config.theme()).thenReturn(Theme.PRIMER_DARK.id());

        runOnFxThread(() -> controller.initialize());

        runOnFxThread(() ->
                assertSame(
                        themeItems.get(Theme.PRIMER_DARK),
                        themeGroup.getSelectedToggle()
                )
        );
    }

    @Test
    void initializeShouldSelectNordLightWhenThemeIsNull() throws Exception {
        when(config.theme()).thenReturn(null);

        runOnFxThread(() -> controller.initialize());

        runOnFxThread(() ->
                assertSame(
                        themeItems.get(Theme.NORD_LIGHT),
                        themeGroup.getSelectedToggle()
                )
        );
    }

    @Test
    void initializeShouldSelectNordLightForUnknownTheme() throws Exception {
        when(config.theme()).thenReturn("UnknownTheme");

        runOnFxThread(() -> controller.initialize());

        runOnFxThread(() ->
                assertSame(
                        themeItems.get(Theme.NORD_LIGHT),
                        themeGroup.getSelectedToggle()
                )
        );
    }

    @Test
    void initializeShouldNotChangeSelectionWhenCurrentThemeItemIsMissing()
            throws Exception {
        runOnFxThread(() -> {
            themeGroup.selectToggle(themeItems.get(Theme.PRIMER_DARK));

            Map<Theme, RadioMenuItem> itemsWithoutNordLight =
                    new EnumMap<>(themeItems);
            itemsWithoutNordLight.remove(Theme.NORD_LIGHT);

            ChatThemeController controllerWithoutNordLight =
                    new ChatThemeController(
                            config,
                            themeGroup,
                            itemsWithoutNordLight,
                            reloadTemplate
                    );

            controllerWithoutNordLight.initialize();
        });

        runOnFxThread(() ->
                assertSame(
                        themeItems.get(Theme.PRIMER_DARK),
                        themeGroup.getSelectedToggle()
                )
        );
    }

    @Test
    void applyThemeShouldSaveThemeAndReloadTemplate() throws Exception {
        runOnFxThread(() -> controller.applyTheme(Theme.PRIMER_DARK));

        verify(config).setTheme(Theme.PRIMER_DARK.id());
        verify(reloadTemplate).run();
    }

    @Test
    void applyThemeShouldApplySelectedTheme() throws Exception {
        String expectedStylesheet =
                new atlantafx.base.theme.PrimerDark().getUserAgentStylesheet();

        runOnFxThread(() -> controller.applyTheme(Theme.PRIMER_DARK));

        assertEquals(
                expectedStylesheet,
                Application.getUserAgentStylesheet()
        );
    }

    @Test
    void selectingThemeItemShouldApplyTheme() throws Exception {
        runOnFxThread(() -> {
            controller.initialize();
            themeItems.get(Theme.NORD_DARK).fire();
        });

        verify(config).setTheme(Theme.NORD_DARK.id());
        verify(reloadTemplate).run();
    }

    @Test
    void selectingThemeItemShouldUpdateSelectedToggle() throws Exception {
        runOnFxThread(() -> {
            controller.initialize();
            themeGroup.selectToggle(themeItems.get(Theme.PRIMER_LIGHT));
        });

        runOnFxThread(() ->
                assertSame(
                        themeItems.get(Theme.PRIMER_LIGHT),
                        themeGroup.getSelectedToggle()
                )
        );
    }

    @Test
    void applyThemeShouldRejectNull() {
        assertThrows(
                NullPointerException.class,
                () -> controller.applyTheme(null)
        );
    }

    @Test
    void constructorShouldRejectNullConfig() {
        assertThrows(
                NullPointerException.class,
                () -> new ChatThemeController(
                        null,
                        themeGroup,
                        themeItems,
                        reloadTemplate
                )
        );
    }

    @Test
    void constructorShouldRejectNullThemeGroup() {
        assertThrows(
                NullPointerException.class,
                () -> new ChatThemeController(
                        config,
                        null,
                        themeItems,
                        reloadTemplate
                )
        );
    }

    @Test
    void constructorShouldRejectNullReloadTemplate() {
        assertThrows(
                NullPointerException.class,
                () -> new ChatThemeController(
                        config,
                        themeGroup,
                        themeItems,
                        null
                )
        );
    }

    @Test
    void constructorShouldRejectNullThemeItems() {
        assertThrows(
                NullPointerException.class,
                () -> new ChatThemeController(
                        config,
                        themeGroup,
                        null,
                        reloadTemplate
                )
        );
    }

    private static void runOnFxThread(Runnable action) throws Exception {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> exception = new AtomicReference<>();

        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                exception.set(throwable);
            } finally {
                latch.countDown();
            }
        });

        assertTrue(latch.await(5, TimeUnit.SECONDS),
                "JavaFX action timed out");

        if (exception.get() != null) {
            throw new AssertionError("JavaFX action failed", exception.get());
        }
    }
}
