package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.view.ViewSwitcher;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

/** "Tab-Gruppen verwenden" in the editor tabs' ⋮ menu: hides the tab bar and shows the tool window in its place. */
public final class UseTabGroupsAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        e.getPresentation().setEnabledAndVisible(e.getProject() != null);
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        if (e.getProject() != null) ViewSwitcher.useTabGroups(e.getProject());
    }
}
