package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

import javax.swing.SwingConstants;

/**
 * "Split Right / Down" and "Split and Move Right / Down" for the tab the tree's context menu is opened on. Replace the
 * tab bar's entries, which outside the tab bar always split off the tab selected in the editor window.
 */
public abstract class SplitTabAction extends AnAction implements DumbAware {

    private final int orientation;
    private final boolean move;

    protected SplitTabAction(int orientation, boolean move) {
        this.orientation = orientation;
        this.move = move;
    }

    public static final class Right extends SplitTabAction {
        public Right() {
            super(SwingConstants.VERTICAL, false);
        }
    }

    public static final class Down extends SplitTabAction {
        public Down() {
            super(SwingConstants.HORIZONTAL, false);
        }
    }

    public static final class MoveRight extends SplitTabAction {
        public MoveRight() {
            super(SwingConstants.VERTICAL, true);
        }
    }

    public static final class MoveDown extends SplitTabAction {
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
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        e.getPresentation().setEnabledAndVisible(tab != null && OpenTabs.canSplit(tab, move));
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        if (tab != null) OpenTabs.split(tab, orientation, move);
    }
}
