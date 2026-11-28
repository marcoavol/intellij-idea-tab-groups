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

/**
 * "Alle darüber / darunter schliessen": closes the unpinned tabs above or below the selected tab in the tree,
 * only among the tabs of the same group (not in subgroups). Replaces the tab bar's "Close All to the Left/Right".
 */
public abstract class CloseSiblingsAction extends AnAction implements DumbAware {

    private final boolean above;

    protected CloseSiblingsAction(boolean above) {
        this.above = above;
    }

    public static final class Above extends CloseSiblingsAction {
        public Above() {
            super(true);
        }
    }

    public static final class Below extends CloseSiblingsAction {
        public Below() {
            super(false);
        }
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        List<TabEntry> toClose = tabsToClose(e);
        e.getPresentation().setVisible(toClose != null);
        e.getPresentation().setEnabled(toClose != null && !toClose.isEmpty());
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        List<TabEntry> toClose = tabsToClose(e);
        if (toClose != null) toClose.forEach(OpenTabs::close);
    }

    /** {@code null} when the context has no tab of the tree; otherwise the unpinned tabs above/below it. */
    private List<TabEntry> tabsToClose(@NotNull AnActionEvent e) {
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        List<TabEntry> siblings = e.getData(TabGroupsDataKeys.SELECTED_TAB_SIBLINGS);
        if (tab == null || siblings == null) return null;
        int index = siblings.indexOf(tab);
        if (index < 0) return null;
        List<TabEntry> range = above ? siblings.subList(0, index) : siblings.subList(index + 1, siblings.size());
        return range.stream().filter(sibling -> !sibling.pinned()).toList();
    }
}
