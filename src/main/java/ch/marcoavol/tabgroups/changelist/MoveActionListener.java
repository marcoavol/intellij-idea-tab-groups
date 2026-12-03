package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.AnActionResult;
import com.intellij.openapi.actionSystem.ex.AnActionListener;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Tells {@link ChangelistMoves} when <i>Move to Another Changelist</i> runs, while the tabs are saved per changelist.
 */
public final class MoveActionListener implements AnActionListener {

    private static final String MOVE_ACTION = "ChangesView.Move";

    @Override
    public void beforeActionPerformed(@NotNull AnAction action, @NotNull AnActionEvent event) {
        ChangelistMoves moves = movesFor(action, event);
        if (moves != null) moves.beforeMove();
    }

    @Override
    public void afterActionPerformed(@NotNull AnAction action, @NotNull AnActionEvent event,
                                     @NotNull AnActionResult result) {
        ChangelistMoves moves = movesFor(action, event);
        if (moves != null) moves.afterMove();
    }

    private static @Nullable ChangelistMoves movesFor(AnAction action, AnActionEvent event) {
        Project project = event.getProject();
        if (project == null || !ChangelistTabsSettings.getInstance().isEnabled()) return null;
        if (!MOVE_ACTION.equals(ActionManager.getInstance().getId(action))) return null;
        return ChangelistMoves.getInstance(project);
    }
}
