package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.changes.ChangeList;
import com.intellij.openapi.vcs.changes.ChangeListListener;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/**
 * Switching the active changelist swaps the open tabs, deleting a changelist forgets its saved tabs. Renaming one
 * needs nothing: the tabs are saved by the changelist's ID. The IDE reports these events on a background thread.
 */
public final class ChangelistListener implements ChangeListListener {

    private final Project project;

    public ChangelistListener(@NotNull Project project) {
        this.project = project;
    }

    @Override
    public void defaultListChanged(ChangeList oldDefaultList, ChangeList newDefaultList, boolean automatic) {
        if (!ChangelistTabsSettings.getInstance().isEnabled()) return;
        if (!(oldDefaultList instanceof LocalChangeList from) || !(newDefaultList instanceof LocalChangeList to)) return;
        if (from.getId().equals(to.getId())) return;
        onEdt(tabs -> tabs.switchTabs(from.getId(), to.getId()));
    }

    @Override
    public void changeListRemoved(ChangeList list) {
        if (list instanceof LocalChangeList removed) onEdt(tabs -> tabs.forget(removed.getId()));
    }

    private void onEdt(Consumer<ChangelistTabs> action) {
        ApplicationManager.getApplication().invokeLater(
                () -> action.accept(ChangelistTabs.getInstance(project)), project.getDisposed());
    }
}
