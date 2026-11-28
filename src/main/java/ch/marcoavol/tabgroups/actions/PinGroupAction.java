package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * "Pin Group" / "Unpin Group" for module and directory groups, like "Pin Tab" for tabs. A pinned group comes first
 * among its sibling groups and is skipped when a parent group is closed. It does not change the pinned state of its
 * tabs, and it is unpinned once its last tab is closed.
 */
public final class PinGroupAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        TabTreeNode group = e.getData(TabGroupsDataKeys.SELECTED_GROUP);
        boolean pinnable = e.getProject() != null && group != null && group.getPinKey() != null;
        e.getPresentation().setEnabledAndVisible(pinnable);
        if (pinnable) {
            e.getPresentation().setText(TabGroupsBundle.message(group.isPinned()
                    ? "action.TabGroups.UnpinGroup.text" : "action.TabGroups.PinGroup.text"));
        }
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        TabTreeNode group = e.getData(TabGroupsDataKeys.SELECTED_GROUP);
        if (project == null || group == null || group.getPinKey() == null) return;
        TabGroupingSettings.getInstance(project).setGroupPinned(group.getPinKey(), !group.isPinned());
    }
}
