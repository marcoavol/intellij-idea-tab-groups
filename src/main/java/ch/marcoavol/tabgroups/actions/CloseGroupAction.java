package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

/**
 * "Close Group": closes all tabs of the selected module / directory / window group, except pinned tabs and the tabs
 * of pinned subgroups.
 */
public final class CloseGroupAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        TabTreeNode group = e.getData(TabGroupsDataKeys.SELECTED_GROUP);
        e.getPresentation().setVisible(group != null);
        e.getPresentation().setEnabled(group != null && !group.getClosableEntries().isEmpty());
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        TabTreeNode group = e.getData(TabGroupsDataKeys.SELECTED_GROUP);
        if (group == null) return;
        for (TabEntry tab : group.getClosableEntries()) OpenTabs.close(tab);
    }
}
