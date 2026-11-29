package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.view.ViewSwitcher;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import com.intellij.ui.content.ContentManager;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** Creates the Tab Groups tool window: the grouped tree, the "Group By" title action and the ⋮ menu entries. */
public final class TabGroupsToolWindowFactory implements ToolWindowFactory, DumbAware {

    public static final String ID = "TabGroups";

    /**
     * Switching happens only through the ⋮ menus, so the tool window has no sidebar button of its own: it is only
     * available while the tab bar is hidden (see {@link ViewSwitcher}). An unavailable tool window has no button and
     * is not restored on project open.
     */
    @Override
    public boolean shouldBeAvailable(@NotNull Project project) {
        return ViewSwitcher.isTabBarHidden();
    }

    /**
     * On project open, the IDE restores the tool window's visibility per project, while the tab placement is an
     * IDE-wide setting that reflects the last switch, so the tab placement wins: if the tab bar is hidden, the tool
     * window is shown even if it was hidden in this project. ({@link ToolWindow#isVisible()} returns the restored
     * value here; a restored visible tool window is shown by the IDE after {@code init}.)
     */
    @Override
    public void init(@NotNull ToolWindow toolWindow) {
        if (!ViewSwitcher.isTabBarHidden() || toolWindow.isVisible()) return;
        ToolWindowManager.getInstance(toolWindow.getProject()).invokeLater(() -> {
            if (!toolWindow.isDisposed() && ViewSwitcher.isTabBarHidden()) toolWindow.show(null);
        });
    }

    /**
     * Called by the IDE the first time the tool window is shown, also on project open while the tab bar is hidden.
     */
    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        addPanel(project, toolWindow);

        ActionManager actionManager = ActionManager.getInstance();
        AnAction groupBy = actionManager.getAction("TabGroups.GroupBy");
        if (groupBy != null) toolWindow.setTitleActions(List.of(groupBy));
        if (actionManager.getAction("TabGroups.ToolWindowMenu") instanceof ActionGroup menu) {
            toolWindow.setAdditionalGearActions(menu);
        }
    }

    /**
     * Adds the tree, unless the tool window has one. Its content is created by the IDE the first time it is shown
     * ({@link #createToolWindowContent}); after {@link #removePanel} it is added again here (see {@link ViewSwitcher}).
     */
    public static void addPanel(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        ContentManager contentManager = toolWindow.getContentManager();
        if (contentManager.getContentCount() > 0) return;
        TabGroupsPanel panel = new TabGroupsPanel(project);
        Content content = ContentFactory.getInstance().createContent(panel, null, false);
        content.setDisposer(panel);
        contentManager.addContent(content);
    }

    /**
     * Removes and disposes the tree, and with it all its listeners, so the plugin does nothing while the tab bar is
     * used. A tool window whose content was never created is left as it is: asking it for its content manager would
     * create the tree.
     */
    public static void removePanel(@NotNull ToolWindow toolWindow) {
        ContentManager contentManager = toolWindow.getContentManagerIfCreated();
        if (contentManager != null) contentManager.removeAllContents(true);
    }
}
