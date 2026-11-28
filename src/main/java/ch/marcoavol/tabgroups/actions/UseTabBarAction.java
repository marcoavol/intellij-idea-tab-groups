package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.view.ViewSwitcher;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

/** "Tab-Leiste verwenden" in the tool window's ⋮ menu: hides the tool window and shows the tab bar in its place. */
public final class UseTabBarAction extends AnAction implements DumbAware {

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
        if (e.getProject() != null) ViewSwitcher.useTabBar(e.getProject());
    }
}
