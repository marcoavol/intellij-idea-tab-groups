package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.view.ViewSwitcher;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.openapi.wm.ex.ToolWindowManagerListener;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import com.intellij.util.messages.MessageBusConnection;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** Creates the Tab Groups tool window: the grouped tree, the "Group By" title action and the ⋮ menu entries. */
public final class TabGroupsToolWindowFactory implements ToolWindowFactory, DumbAware {

    public static final String ID = "TabGroups";

    /**
     * On project open, the IDE restores the tool window's visibility per project, while the tab placement is an
     * IDE-wide setting that reflects the last switch, so the tab placement wins: the tool window is shown exactly
     * when the tab bar is hidden.
     * <p>
     * {@code init} runs while the restored state is being applied: {@link ToolWindow#isVisible()} already returns
     * the restored value, but the tool window is only shown after {@code init}, in a separate task that runs after
     * anything queued here. A restored visible tool window is therefore hidden once it has actually been shown.
     */
    @Override
    public void init(@NotNull ToolWindow toolWindow) {
        Project project = toolWindow.getProject();
        boolean restoredVisible = toolWindow.isVisible();
        boolean tabBarHidden = ViewSwitcher.isTabBarHidden();

        if (restoredVisible && !tabBarHidden) {
            MessageBusConnection connection = project.getMessageBus().connect(toolWindow.getDisposable());
            connection.subscribe(ToolWindowManagerListener.TOPIC, new ToolWindowManagerListener() {
                @Override
                public void toolWindowShown(@NotNull ToolWindow shown) {
                    if (!ID.equals(shown.getId())) return;
                    connection.disconnect();
                    ApplicationManager.getApplication().invokeLater(() -> {
                        if (!shown.isDisposed() && !ViewSwitcher.isTabBarHidden()) shown.hide(null);
                    });
                }
            });
        } else if (!restoredVisible && tabBarHidden) {
            ToolWindowManager.getInstance(project).invokeLater(() -> {
                if (!toolWindow.isDisposed() && ViewSwitcher.isTabBarHidden()) toolWindow.show(null);
            });
        }
    }

    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        TabGroupsPanel panel = new TabGroupsPanel(project);
        Content content = ContentFactory.getInstance().createContent(panel, null, false);
        content.setDisposer(panel);
        toolWindow.getContentManager().addContent(content);

        ActionManager actionManager = ActionManager.getInstance();
        AnAction groupBy = actionManager.getAction("TabGroups.GroupBy");
        if (groupBy != null) toolWindow.setTitleActions(List.of(groupBy));
        if (actionManager.getAction("TabGroups.ToolWindowMenu") instanceof ActionGroup menu) {
            toolWindow.setAdditionalGearActions(menu);
        }
    }
}
