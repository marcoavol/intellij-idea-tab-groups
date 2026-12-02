package ch.marcoavol.tabgroups.settings;

import com.intellij.ide.ui.UISettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.PropertyKey;

/**
 * <i>When the current tab is closed, activate</i> in Settings › Editor › General › Editor Tabs › Closing Policy: the
 * tab the IDE selects when the selected tab of an editor window is closed, also from the tool window. Two IDE
 * settings, of which <i>Most recently opened tab</i> wins.
 */
enum TabToActivate {
    LEFT("settings.activateLeftTab"),
    RIGHT("settings.activateRightTab"),
    MOST_RECENT("settings.activateMostRecentTab");

    private final @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String textKey;

    TabToActivate(@NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String textKey) {
        this.textKey = textKey;
    }

    @NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String textKey() {
        return textKey;
    }

    static @NotNull TabToActivate get() {
        UISettings settings = UISettings.getInstance();
        if (settings.getState().getActiveMruEditorOnClose()) return MOST_RECENT;
        return settings.getActiveRightEditorOnClose() ? RIGHT : LEFT;
    }

    void set() {
        UISettings settings = UISettings.getInstance();
        settings.getState().setActiveMruEditorOnClose(this == MOST_RECENT);
        settings.setActiveRightEditorOnClose(this == RIGHT);
    }
}
