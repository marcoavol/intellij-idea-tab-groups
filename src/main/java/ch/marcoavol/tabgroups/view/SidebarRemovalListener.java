package ch.marcoavol.tabgroups.view;

import ch.marcoavol.tabgroups.toolwindow.TabGroupsToolWindowFactory;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.openapi.wm.ex.ToolWindowManagerListener;
import org.jetbrains.annotations.NotNull;

/**
 * "Remove from Sidebar" in the tool window's ⋮ menu is added by the platform and cannot be hidden. Removing the
 * Tab Groups tool window that way would leave neither the tool window nor the tab bar, so the tab bar is shown
 * again instead, at the tool window's position (like "Use Tab Bar").
 */
public final class SidebarRemovalListener implements ToolWindowManagerListener {

    private final Project project;

    public SidebarRemovalListener(@NotNull Project project) {
        this.project = project;
    }

    @Override
    public void stateChanged(@NotNull ToolWindowManager toolWindowManager, @NotNull ToolWindowManagerEventType changeType) {
        if (changeType != ToolWindowManagerEventType.HideToolWindow || !ViewSwitcher.isTabBarHidden()) return;
        ToolWindow toolWindow = toolWindowManager.getToolWindow(TabGroupsToolWindowFactory.ID);
        if (toolWindow == null || toolWindow.isShowStripeButton()) return; // only hidden, not removed
        ApplicationManager.getApplication().invokeLater(() -> {
            if (ViewSwitcher.isTabBarHidden()) ViewSwitcher.useTabBar(project);
        }, project.getDisposed());
    }
}
