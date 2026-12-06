package omut.aichat.ui.controller;

import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleGroup;
import omut.aichat.config.AppConfig;
import omut.aichat.ui.Theme;

import java.util.Map;
import java.util.Objects;

public class ChatThemeController {

    private final AppConfig config;
    private final ToggleGroup themeGroup;
    private final Map<Theme, RadioMenuItem> themeItems;
    private final Runnable reloadTemplate;

    public ChatThemeController(
            AppConfig config,
            ToggleGroup themeGroup,
            Map<Theme, RadioMenuItem> themeItems,
            Runnable reloadTemplate
    ) {
        this.config = Objects.requireNonNull(config);
        this.themeGroup = Objects.requireNonNull(themeGroup);
        this.themeItems = Map.copyOf(themeItems);
        this.reloadTemplate = Objects.requireNonNull(reloadTemplate);
    }

    public void initialize() {
        themeItems.forEach((theme, item) -> {
            item.setUserData(theme.id());
            item.setOnAction(_ -> applyTheme(theme));
        });

        selectCurrentTheme();
    }

    public void applyTheme(Theme theme) {
        Objects.requireNonNull(theme);

        config.setTheme(theme.id());
        theme.apply();
        reloadTemplate.run();
    }

    private void selectCurrentTheme() {
        Theme currentTheme = Theme.fromId(config.theme());
        RadioMenuItem item = themeItems.get(currentTheme);

        if (item != null) {
            themeGroup.selectToggle(item);
        }
    }
}
