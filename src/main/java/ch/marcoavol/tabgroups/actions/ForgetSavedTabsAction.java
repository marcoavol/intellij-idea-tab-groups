package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.changelist.ChangelistTabs;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.VcsDataKeys;
import com.intellij.openapi.vcs.changes.ChangeList;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;

/**
 * "Forget Saved Tabs" in the context menu of changelists in the Commit tool window. Only shown for changelists with
 * saved tabs.
 */
public final class ForgetSavedTabsAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        e.getPresentation().setEnabledAndVisible(!changelistsWithSavedTabs(e).isEmpty());
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        ChangelistTabs tabs = ChangelistTabs.getInstance(project);
        for (String id : changelistsWithSavedTabs(e)) tabs.forget(id);
    }

    /** IDs of the selected changelists that have saved tabs. */
    private static List<String> changelistsWithSavedTabs(AnActionEvent e) {
        Project project = e.getProject();
        ChangeList[] selected = e.getData(VcsDataKeys.CHANGE_LISTS);
        if (project == null || selected == null || !ChangelistTabsSettings.getInstance().isEnabled()) return List.of();
        ChangelistTabs tabs = ChangelistTabs.getInstance(project);
        return Arrays.stream(selected)
                .filter(LocalChangeList.class::isInstance)
                .map(list -> ((LocalChangeList) list).getId())
                .filter(tabs::hasSavedTabs)
                .toList();
    }
}
