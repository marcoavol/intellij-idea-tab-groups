package ch.marcoavol.tabgroups.view;

import com.intellij.ide.ui.UISettings;
import com.intellij.ide.ui.UISettingsListener;
import org.jetbrains.annotations.NotNull;

/**
 * The tab bar can also be shown again outside the plugin, by choosing a tab placement other than "None" in
 * Configure Editor Tabs. The tool window is then hidden like with "Use Tab Bar", so the tab bar and the tool window
 * are never visible together. The tab bar stays where it was placed.
 * <p>
 * While the tab bar is used, this only compares the tab placement: the tool window is not in use then.
 */
public final class TabPlacementListener implements UISettingsListener {

    @Override
    public void uiSettingsChanged(@NotNull UISettings uiSettings) {
        if (uiSettings.getEditorTabPlacement() == UISettings.TABS_NONE) return;
        if (ViewSwitcher.isToolWindowInUse()) ViewSwitcher.hideToolWindows();
    }
}
