package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.RoamingType;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectManager;
import org.jetbrains.annotations.NotNull;

/**
 * Whether the tabs are saved and restored per changelist, and what happens to them when all files of a changelist are
 * moved to another one, IDE-wide. Stored locally only (no settings sync); the tabs themselves are stored per project
 * (see {@link ChangelistTabs}).
 */
@Service(Service.Level.APP)
@State(name = "TabGroupsChangelistTabsSettings", storages = @Storage(value = "tabGroups.xml", roamingType = RoamingType.DISABLED))
public final class ChangelistTabsSettings implements PersistentStateComponent<ChangelistTabsSettings.State> {

    /** What happens to the tabs of a changelist when <i>Move to Another Changelist</i> moved all its files. */
    public enum MoveChoice {
        /** Leaves the tabs of both changelists as they are. */
        KEEP_SEPARATE,
        /** Replaces the tabs of the other changelist with them. */
        REPLACE,
        /** Adds the tabs to those of the other changelist. */
        ADD,
        /** Asks with a notification (see {@link MovedTabsNotification}). */
        ASK
    }

    public static final class State {
        public boolean enabled = false;
        public MoveChoice moveChoice = MoveChoice.ASK;
    }

    private State state = new State();

    public static ChangelistTabsSettings getInstance() {
        return ApplicationManager.getApplication().getService(ChangelistTabsSettings.class);
    }

    public boolean isEnabled() {
        return state.enabled;
    }

    /** Turning it off forgets the saved tabs: of the open projects now, of the others when they are opened. */
    public void setEnabled(boolean enabled) {
        if (state.enabled == enabled) return;
        state.enabled = enabled;
        if (enabled) return;
        for (Project project : ProjectManager.getInstance().getOpenProjects()) {
            ChangelistTabs tabs = project.getServiceIfCreated(ChangelistTabs.class);
            if (tabs != null) tabs.forgetAll();
        }
    }

    public @NotNull MoveChoice getMoveChoice() {
        return state.moveChoice;
    }

    public void setMoveChoice(@NotNull MoveChoice moveChoice) {
        state.moveChoice = moveChoice;
    }

    @Override
    public @NotNull State getState() {
        return state;
    }

    @Override
    public void loadState(@NotNull State state) {
        this.state = state;
    }
}
