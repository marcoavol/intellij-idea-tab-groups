package ch.marcoavol.tabgroups.changelist;

import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings.MoveChoice;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;

/**
 * Finds the changelists whose files were all moved to another one with <i>Move to Another Changelist</i>, not by
 * drag and drop, and gives their tabs to that one as chosen in the settings, or asks. The action moves the files
 * right away, the IDE reports the move afterwards. Nothing happens if neither changelist has tabs. Call on the EDT.
 */
@Service(Service.Level.PROJECT)
public final class ChangelistMoves {

    private final Project project;
    /** IDs of the changelists with files while the action runs. */
    private Set<String> withFiles = Set.of();
    /** IDs of the changelists the action left without files, until their move is reported. */
    private final Set<String> emptied = new HashSet<>();

    public ChangelistMoves(@NotNull Project project) {
        this.project = project;
    }

    public static ChangelistMoves getInstance(@NotNull Project project) {
        return project.getService(ChangelistMoves.class);
    }

    void beforeMove() {
        withFiles = new HashSet<>();
        for (LocalChangeList list : ChangeListManager.getInstance(project).getChangeLists()) {
            if (!list.getChanges().isEmpty()) withFiles.add(list.getId());
        }
    }

    void afterMove() {
        ChangeListManager changelists = ChangeListManager.getInstance(project);
        for (String id : withFiles) {
            LocalChangeList list = changelists.getChangeList(id);
            if (list != null && list.getChanges().isEmpty()) emptied.add(id);
        }
        withFiles = Set.of();
    }

    /** Files were moved from one changelist to another: acts if the action left the first one without files. */
    void changesMoved(@NotNull String fromId, @NotNull String toId) {
        if (!emptied.remove(fromId)) return;
        ChangeListManager changelists = ChangeListManager.getInstance(project);
        LocalChangeList from = changelists.getChangeList(fromId);
        LocalChangeList to = changelists.getChangeList(toId);
        if (from != null && to != null && from.getChanges().isEmpty()) handleTabs(fromId, toId);
    }

    /** All files of the first changelist were moved to the other: applies the choice in the settings, or asks. */
    void handleTabs(@NotNull String fromId, @NotNull String toId) {
        ChangelistTabs tabs = ChangelistTabs.getInstance(project);
        if (!tabs.hasTabs(fromId) && !tabs.hasTabs(toId)) return;
        MoveChoice choice = ChangelistTabsSettings.getInstance().getMoveChoice();
        if (choice == MoveChoice.ASK) MovedTabsNotification.show(project, fromId, toId);
        else apply(choice, fromId, toId);
    }

    /** Adds or replaces the tabs as chosen; nothing happens if they are kept separate. */
    void apply(@NotNull MoveChoice choice, @NotNull String fromId, @NotNull String toId) {
        if (choice == MoveChoice.ADD || choice == MoveChoice.REPLACE) {
            ChangelistTabs.getInstance(project).moveTabs(fromId, toId, choice == MoveChoice.REPLACE);
        }
    }
}
