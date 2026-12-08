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
import org.jetbrains.annotations.Nullable;

import javax.swing.SwingConstants;
import java.util.List;

/**
 * "Split Right / Down" and "Split and Move Right / Down" for the tab the tree's context menu is opened on, or for all
 * tabs of a module or directory group, including its subgroups. For a tab they replace the tab bar's entries, which
 * outside the tab bar always split off the tab selected in the editor window.
 */
public abstract class SplitTabsAction extends AnAction implements DumbAware {

    private final int orientation;
    private final boolean move;

    protected SplitTabsAction(int orientation, boolean move) {
        this.orientation = orientation;
        this.move = move;
    }

    public static final class Right extends SplitTabsAction {
        public Right() {
            super(SwingConstants.VERTICAL, false);
        }
    }

    public static final class Down extends SplitTabsAction {
        public Down() {
            super(SwingConstants.HORIZONTAL, false);
        }
    }

    public static final class MoveRight extends SplitTabsAction {
        public MoveRight() {
            super(SwingConstants.VERTICAL, true);
        }
    }

    public static final class MoveDown extends SplitTabsAction {
        public MoveDown() {
            super(SwingConstants.HORIZONTAL, true);
        }
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        List<TabEntry> tabs = tabsOf(e);
        e.getPresentation().setVisible(tabs != null);
        e.getPresentation().setEnabled(tabs != null && OpenTabs.canSplit(tabs, move));
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        List<TabEntry> tabs = tabsOf(e);
        if (tabs != null) OpenTabs.split(tabs, orientation, move);
    }

    /** The clicked tab, or the tabs of the clicked module or directory group; {@code null} for anything else. */
    private static @Nullable List<TabEntry> tabsOf(@NotNull AnActionEvent e) {
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        if (tab != null) return List.of(tab);
        TabTreeNode group = e.getData(TabGroupsDataKeys.SELECTED_GROUP);
        if (group == null) return null;
        return switch (group.getKind()) {
            case MODULE, DIRECTORY -> group.getEntries();
            default -> null;
        };
    }
}
