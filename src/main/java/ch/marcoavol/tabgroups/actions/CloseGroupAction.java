package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** "Gruppe schliessen": closes all tabs of the selected module / directory / window group, except pinned ones. */
public final class CloseGroupAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        List<TabEntry> tabs = e.getData(TabGroupsDataKeys.SELECTED_GROUP_TABS);
        e.getPresentation().setVisible(tabs != null);
        e.getPresentation().setEnabled(tabs != null && tabs.stream().anyMatch(tab -> !tab.pinned()));
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        List<TabEntry> tabs = e.getData(TabGroupsDataKeys.SELECTED_GROUP_TABS);
        if (tabs == null) return;
        for (TabEntry tab : tabs) {
            if (!tab.pinned()) OpenTabs.close(tab);
        }
    }
}
