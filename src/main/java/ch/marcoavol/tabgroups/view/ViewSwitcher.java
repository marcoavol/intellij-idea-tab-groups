package ch.marcoavol.tabgroups.view;

import ch.marcoavol.tabgroups.toolwindow.TabGroupsToolWindowFactory;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectManager;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowAnchor;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.ui.content.ContentManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Switches between the standard editor tab bar and the Tab Groups tool window. The position of the view
 * being left is always carried over to the new view (see {@link ViewPosition}).
 * <p>
 * The tab placement is an IDE-wide setting, so the switch applies to all open projects. The tool window is only
 * available while the tab bar is hidden, so it has no sidebar button of its own. While the tab bar is used, the tool
 * window has no content either: its tree and the tree's listeners are disposed, so the plugin does nothing.
 */
public final class ViewSwitcher {

    private ViewSwitcher() {
    }

    /** Hides the tab bar and shows the tool window where the tab bar was. */
    public static void useTabGroups(@NotNull Project project) {
        UISettings uiSettings = UISettings.getInstance();
        ToolWindowAnchor anchor = ViewPosition.anchorForTabPlacement(uiSettings.getEditorTabPlacement());

        // Hide the tab bar first, so the tool window is never shown while the tab bar is still visible.
        uiSettings.setEditorTabPlacement(UISettings.TABS_NONE);
        uiSettings.fireUISettingsChanged();

        for (Project openProject : ProjectManager.getInstance().getOpenProjects()) {
            ToolWindow toolWindow = toolWindow(openProject);
            if (toolWindow == null) continue;
            toolWindow.setAvailable(true);
            toolWindow.setAnchor(anchor, null);
            // A tool window that was never shown gets its tree from the IDE when it is shown below.
            if (toolWindow.getContentManagerIfCreated() != null) {
                TabGroupsToolWindowFactory.addPanel(openProject, toolWindow);
            }
            if (openProject == project) {
                toolWindow.activate(null, false);
            } else {
                toolWindow.show(null);
            }
        }
    }

    /** Hides the tool window and shows the tab bar where the tool window was. */
    public static void useTabBar(@NotNull Project project) {
        ToolWindow current = toolWindow(project);
        ToolWindowAnchor anchor = current != null ? current.getAnchor() : ToolWindowAnchor.TOP;

        // Hide the tool window first, so TabPlacementListener finds nothing left to do.
        hideToolWindows();

        UISettings uiSettings = UISettings.getInstance();
        uiSettings.setEditorTabPlacement(ViewPosition.tabPlacementForAnchor(anchor));
        uiSettings.fireUISettingsChanged();
    }

    /**
     * Hides the tool window in all open projects, removes its sidebar button and disposes its tree and the tree's
     * listeners. Leaves the tab placement as it is.
     */
    public static void hideToolWindows() {
        for (Project openProject : ProjectManager.getInstance().getOpenProjects()) {
            ToolWindow toolWindow = toolWindow(openProject);
            if (toolWindow == null) continue;
            toolWindow.hide(null);
            toolWindow.setAvailable(false); // no sidebar button while the tab bar is used
            TabGroupsToolWindowFactory.removePanel(toolWindow); // and no tree or listeners
        }
    }

    /** Whether the tool window is still in use in any open project: available, or with its tree. */
    public static boolean isToolWindowInUse() {
        for (Project openProject : ProjectManager.getInstance().getOpenProjects()) {
            ToolWindow toolWindow = toolWindow(openProject);
            if (toolWindow == null) continue;
            if (toolWindow.isAvailable()) return true;
            ContentManager contentManager = toolWindow.getContentManagerIfCreated();
            if (contentManager != null && contentManager.getContentCount() > 0) return true;
        }
        return false;
    }

    public static boolean isTabBarHidden() {
        return UISettings.getInstance().getEditorTabPlacement() == UISettings.TABS_NONE;
    }

    private static @Nullable ToolWindow toolWindow(@NotNull Project project) {
        if (project.isDisposed()) return null;
        return ToolWindowManager.getInstance(project).getToolWindow(TabGroupsToolWindowFactory.ID);
    }
}
