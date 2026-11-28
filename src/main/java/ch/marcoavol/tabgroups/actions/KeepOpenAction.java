package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

/** "Keep Open": turns the current preview tab into a regular tab. Only shown while a preview tab exists. */
public final class KeepOpenAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        e.getPresentation().setEnabledAndVisible(project != null && OpenTabs.findPreviewFile(project) != null);
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        VirtualFile preview = OpenTabs.findPreviewFile(project);
        if (preview != null) OpenTabs.keepOpen(project, preview);
    }
}
