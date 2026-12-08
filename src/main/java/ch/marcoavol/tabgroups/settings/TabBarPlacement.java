package ch.marcoavol.tabgroups.settings;

import ch.marcoavol.tabgroups.toolwindow.TabGroupsToolWindowFactory;
import com.intellij.ide.ui.UISettings;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.IdeFocusManager;
import com.intellij.openapi.wm.IdeFrame;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowAnchor;
import com.intellij.openapi.wm.ToolWindowManager;
import org.jetbrains.annotations.Nullable;

import javax.swing.SwingConstants;

/**
 * <i>Hide default tab bar</i>: whether the editor tab bar is hidden (<i>Tab placement: None</i>), as the tool window
 * shows the open tabs. The plugin hides it once, the first time it starts; showing it again puts it on the side where
 * the Tab Groups tool window is docked.
 */
public final class TabBarPlacement {

    /** Set once the tab bar was hidden on the first start, so that it stays as the user sets it afterwards. */
    private static final String HIDDEN_ON_FIRST_START = "ch.marcoavol.tabgroups.tabBarHiddenOnFirstStart";

    private TabBarPlacement() {
    }

    static boolean isHidden() {
        return UISettings.getInstance().getEditorTabPlacement() == UISettings.TABS_NONE;
    }

    /** Hides the tab bar, or shows it on the side of the tool window. The caller fires the UI settings change. */
    static void setHidden(boolean hidden) {
        UISettings.getInstance().setEditorTabPlacement(hidden ? UISettings.TABS_NONE : sideOf(toolWindowAnchor()));
    }

    /** Whether the plugin starts for the first time (since version 1.4.0, which records it). */
    public static boolean isFirstStart() {
        return !PropertiesComponent.getInstance().isTrueValue(HIDDEN_ON_FIRST_START);
    }

    /** Hides the tab bar the first time the plugin starts, and never again. */
    public static void hideOnFirstStart() {
        if (!isFirstStart()) return;
        PropertiesComponent.getInstance().setValue(HIDDEN_ON_FIRST_START, true);
        if (isHidden()) return;
        setHidden(true);
        UISettings.getInstance().fireUISettingsChanged();
    }

    /** The tab placement on the side of the anchor; at the top for a tool window above the editor or none. */
    static int sideOf(@Nullable ToolWindowAnchor anchor) {
        if (ToolWindowAnchor.LEFT.equals(anchor)) return SwingConstants.LEFT;
        if (ToolWindowAnchor.RIGHT.equals(anchor)) return SwingConstants.RIGHT;
        if (ToolWindowAnchor.BOTTOM.equals(anchor)) return SwingConstants.BOTTOM;
        return SwingConstants.TOP;
    }

    /** Where the tool window is docked in the project window last used, which the Settings dialog belongs to. */
    private static @Nullable ToolWindowAnchor toolWindowAnchor() {
        IdeFrame frame = IdeFocusManager.getGlobalInstance().getLastFocusedFrame();
        Project project = frame != null ? frame.getProject() : null;
        if (project == null || project.isDisposed()) return null;
        ToolWindow toolWindow = ToolWindowManager.getInstance(project).getToolWindow(TabGroupsToolWindowFactory.ID);
        return toolWindow != null ? toolWindow.getAnchor() : null;
    }
}
