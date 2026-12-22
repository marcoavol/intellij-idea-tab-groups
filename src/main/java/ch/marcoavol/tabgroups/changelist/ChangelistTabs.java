package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.components.StoragePathMacros;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The tabs saved per changelist of a project, by the changelist's ID, so they stay with a renamed changelist. Kept
 * locally in the workspace file. Only the inactive changelists have saved tabs: the tabs of the active one are the
 * open ones. Call on the EDT.
 */
@Service(Service.Level.PROJECT)
@State(name = "TabGroupsChangelistTabs", storages = @Storage(StoragePathMacros.WORKSPACE_FILE))
public final class ChangelistTabs implements PersistentStateComponent<ChangelistTabs.State> {

    public static final class State {
        /** The saved tabs by changelist ID. */
        public Map<String, TabSnapshot> snapshots = new LinkedHashMap<>();
    }

    private final Project project;
    private State state = new State();

    public ChangelistTabs(@NotNull Project project) {
        this.project = project;
    }

    public static ChangelistTabs getInstance(@NotNull Project project) {
        return project.getService(ChangelistTabs.class);
    }

    /**
     * Saves the open tabs for the changelist that was active, unless it was deleted, and opens the tabs saved for
     * the one that is active now. Without saved tabs, it starts with none.
     */
    void switchTabs(@NotNull String fromId, @NotNull String toId) {
        if (ChangeListManager.getInstance(project).getChangeList(fromId) != null) {
            state.snapshots.put(fromId, TabSwitcher.capture(project));
        }
        TabSnapshot saved = state.snapshots.remove(toId);
        TabSwitcher.restore(project, saved != null ? saved : new TabSnapshot());
    }

    /**
     * Gives the tabs of a changelist to another one, after all its files were moved there: its open tabs if it is
     * the active changelist, which stay open, otherwise its saved tabs, which it no longer keeps. They replace the
     * tabs of the other changelist or are added to them, to the open ones if it is the active changelist, otherwise
     * to the saved ones. Without tabs to move, replacing leaves the other changelist without tabs.
     */
    void moveTabs(@NotNull String fromId, @NotNull String toId, boolean replace) {
        ChangeListManager changelists = ChangeListManager.getInstance(project);
        if (changelists.getChangeList(toId) == null) return;
        TabSnapshot moved = tabsOf(fromId);
        state.snapshots.remove(fromId);
        if (isActive(toId)) {
            if (replace) TabSwitcher.restore(project, moved);
            else TabSwitcher.add(project, moved);
            return;
        }
        TabSnapshot saved = state.snapshots.get(toId);
        if (replace || saved == null) state.snapshots.put(toId, moved);
        else saved.add(moved);
    }

    /** Whether a changelist has tabs: open ones if it is the active changelist, otherwise saved ones. */
    boolean hasTabs(@NotNull String changelistId) {
        return !tabsOf(changelistId).isEmpty();
    }

    private TabSnapshot tabsOf(String changelistId) {
        if (isActive(changelistId)) return TabSwitcher.capture(project);
        return state.snapshots.getOrDefault(changelistId, new TabSnapshot());
    }

    private boolean isActive(String changelistId) {
        return changelistId.equals(ChangeListManager.getInstance(project).getDefaultChangeList().getId());
    }

    /**
     * Gives the open tabs to an inactive changelist, like {@link #moveTabs} from the active one, and closes them, so
     * that the active changelist starts afresh. Nothing happens if the other changelist no longer exists.
     */
    public void moveOpenTabs(@NotNull String toId, boolean replace) {
        ChangeListManager changelists = ChangeListManager.getInstance(project);
        String activeId = changelists.getDefaultChangeList().getId();
        if (toId.equals(activeId) || changelists.getChangeList(toId) == null) return;
        moveTabs(activeId, toId, replace);
        TabSwitcher.restore(project, new TabSnapshot());
    }

    void forget(@NotNull String changelistId) {
        state.snapshots.remove(changelistId);
    }

    void forgetAll() {
        state.snapshots.clear();
    }

    /** See {@link TabSnapshot#moved}. */
    void moved(@NotNull String oldUrl, @NotNull String newUrl) {
        for (TabSnapshot snapshot : state.snapshots.values()) snapshot.moved(oldUrl, newUrl);
    }

    @Override
    public @NotNull State getState() {
        return state;
    }

    /** Tabs saved before the setting was turned off, while the project was closed, are forgotten. */
    @Override
    public void loadState(@NotNull State state) {
        this.state = ChangelistTabsSettings.getInstance().isEnabled() ? state : new State();
    }
}
