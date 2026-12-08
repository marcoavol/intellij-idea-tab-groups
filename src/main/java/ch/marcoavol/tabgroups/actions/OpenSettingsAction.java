package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.settings.TabGroupsConfigurable;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.options.ShowSettingsUtil;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

/**
 * "Tab Groups Settings…", the gear among the tool window's title actions: opens Settings › Editor › General › Editor
 * Tabs (Tab Groups).
 */
public final class OpenSettingsAction extends AnAction implements DumbAware {

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        ShowSettingsUtil.getInstance().showSettingsDialog(e.getProject(), TabGroupsConfigurable.class);
    }
}
