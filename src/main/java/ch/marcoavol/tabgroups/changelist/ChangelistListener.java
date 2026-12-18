package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.changes.Change;
import com.intellij.openapi.vcs.changes.ChangeList;
import com.intellij.openapi.vcs.changes.ChangeListListener;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Switching the active changelist swaps the open tabs, deleting a changelist forgets its saved tabs, and moving all
 * files of a changelist to another one may give its tabs to that one (see {@link ChangelistMoves}). Renaming one needs
 * nothing: the tabs are saved by the changelist's ID. The IDE reports these events on a background thread, in order.
 *
 * <p>The IDE also makes another changelist active for a moment and then switches back, e.g. to run the checks before
 * a commit or <i>Create Patch</i>, to apply a patch or to cherry-pick. Such automatic switches keep the open tabs.
 */
public final class ChangelistListener implements ChangeListListener {

    private final Project project;

    public ChangelistListener(@NotNull Project project) {
        this.project = project;
    }

    @Override
    public void defaultListChanged(ChangeList oldDefaultList, ChangeList newDefaultList, boolean automatic) {
        if (automatic || !ChangelistTabsSettings.getInstance().isEnabled()) return;
        if (!(oldDefaultList instanceof LocalChangeList from) || !(newDefaultList instanceof LocalChangeList to)) return;
        if (from.getId().equals(to.getId())) return;
        onEdt(() -> ChangelistTabs.getInstance(project).switchTabs(from.getId(), to.getId()));
    }

    @Override
    public void changesMoved(Collection<? extends Change> changes, ChangeList fromList, ChangeList toList) {
        if (!ChangelistTabsSettings.getInstance().isEnabled()) return;
        if (!(fromList instanceof LocalChangeList from) || !(toList instanceof LocalChangeList to)) return;
        onEdt(() -> ChangelistMoves.getInstance(project).changesMoved(from.getId(), to.getId()));
    }

    @Override
    public void changeListRemoved(ChangeList list) {
        if (list instanceof LocalChangeList removed) {
            onEdt(() -> ChangelistTabs.getInstance(project).forget(removed.getId()));
        }
    }

    private void onEdt(Runnable action) {
        ApplicationManager.getApplication().invokeLater(action, project.getDisposed());
    }
}
