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

    public boolean hasSavedTabs(@NotNull String changelistId) {
        return state.snapshots.containsKey(changelistId);
    }

    public void forget(@NotNull String changelistId) {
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
