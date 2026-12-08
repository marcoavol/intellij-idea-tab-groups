package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.OrderSettings;
import ch.marcoavol.tabgroups.settings.TabBarPlacement;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Creates the Tab Groups tool window: the grouped tree and its title actions "Move Tabs to Another Changelist…",
 * "Group By" and "Tab Groups Settings…".
 */
public final class TabGroupsToolWindowFactory implements ToolWindowFactory, DumbAware {

    public static final String ID = "TabGroups";

    private static final List<String> TITLE_ACTIONS =
            List.of("TabGroups.MoveTabsToChangelist", "TabGroups.GroupBy", "TabGroups.OpenSettings");

    /**
     * Called by the IDE when it adds the tool window to a project, also right after the plugin is installed. The tab
     * bar is changed on the EDT, like any UI setting. The order settings are taken over from the Project view before
     * the first start is recorded, which tells a new installation from an update.
     */
    @Override
    public void init(@NotNull ToolWindow toolWindow) {
        Project project = toolWindow.getProject();
        ApplicationManager.getApplication().invokeLater(() -> {
            OrderSettings.getInstance().takeOver(project, TabBarPlacement.isFirstStart());
            TabBarPlacement.hideOnFirstStart();
        }, project.getDisposed());
    }

    /** Called by the IDE the first time the tool window is shown, also on project open if it was left open. */
    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        TabGroupsPanel panel = new TabGroupsPanel(project);
        Content content = ContentFactory.getInstance().createContent(panel, null, false);
        content.setDisposer(panel);
        toolWindow.getContentManager().addContent(content);

        ActionManager actionManager = ActionManager.getInstance();
        toolWindow.setTitleActions(
                TITLE_ACTIONS.stream().map(actionManager::getAction).filter(Objects::nonNull).toList());
    }
}
