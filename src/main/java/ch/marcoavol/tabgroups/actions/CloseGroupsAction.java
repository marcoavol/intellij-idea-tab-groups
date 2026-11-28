package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.GroupClosing;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Function;

/**
 * The group counterparts of the editor tab bar's close actions ("Close Other Tabs", "Close All Tabs",
 * "Close Unmodified Tabs", "Close Tabs Above/Below"), shown in the context menu of a group node.
 * Which tabs they close is decided by {@link GroupClosing}; pinned tabs always stay open.
 */
public abstract class CloseGroupsAction extends AnAction implements DumbAware {

    private final Function<List<TabTreeNode>, List<TabEntry>> tabsToClose;

    protected CloseGroupsAction(@NotNull Function<List<TabTreeNode>, List<TabEntry>> tabsToClose) {
        this.tabsToClose = tabsToClose;
    }

    public static final class Others extends CloseGroupsAction {
        public Others() {
            super(GroupClosing::others);
        }
    }

    public static final class All extends CloseGroupsAction {
        public All() {
            super(GroupClosing::all);
        }
    }

    public static final class Unmodified extends CloseGroupsAction {
        public Unmodified() {
            super(path -> GroupClosing.unmodified(path, OpenTabs::isModified));
        }
    }

    public static final class Above extends CloseGroupsAction {
        public Above() {
            super(path -> GroupClosing.siblingGroups(path, true));
        }
    }

    public static final class Below extends CloseGroupsAction {
        public Below() {
            super(path -> GroupClosing.siblingGroups(path, false));
        }
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        List<TabTreeNode> path = e.getData(TabGroupsDataKeys.SELECTED_GROUP_PATH);
        e.getPresentation().setVisible(path != null);
        e.getPresentation().setEnabled(path != null && !tabsToClose.apply(path).isEmpty());
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        List<TabTreeNode> path = e.getData(TabGroupsDataKeys.SELECTED_GROUP_PATH);
        if (path != null) tabsToClose.apply(path).forEach(OpenTabs::close);
    }
}
