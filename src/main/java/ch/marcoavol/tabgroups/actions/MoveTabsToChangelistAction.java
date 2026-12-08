package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.changelist.ChangelistTabs;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings;
import ch.marcoavol.tabgroups.changelist.MoveTabsDialog;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * "Move Tabs to Another Changelist…" among the tool window's title actions: gives the open tabs and pinned groups to another
 * changelist, as chosen in {@link MoveTabsDialog}, and closes them. Only shown while the tabs are saved per changelist,
 * and greyed out without another changelist.
 */
public final class MoveTabsToChangelistAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        boolean visible = project != null && ChangelistTabsSettings.getInstance().isEnabled();
        e.getPresentation().setVisible(visible);
        e.getPresentation().setEnabled(visible && !otherChangelists(project).isEmpty());
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        List<LocalChangeList> targets = otherChangelists(project);
        if (targets.isEmpty()) return;
        MoveTabsDialog dialog = new MoveTabsDialog(project, targets);
        if (dialog.showAndChoose()) {
            ChangelistTabs.getInstance(project).moveOpenTabs(dialog.getTarget().getId(), dialog.isReplace());
        }
    }

    /** The changelists other than the active one. */
    private static List<LocalChangeList> otherChangelists(Project project) {
        return ChangeListManager.getInstance(project).getChangeLists().stream()
                .filter(list -> !list.isDefault()).toList();
    }
}
