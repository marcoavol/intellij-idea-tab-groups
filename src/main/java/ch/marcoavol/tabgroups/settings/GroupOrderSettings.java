package ch.marcoavol.tabgroups.settings;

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
 * How the groups are sorted, IDE-wide like the order of the tabs. Stored locally only (no settings sync); the order
 * of manually sorted groups is stored per project (see {@link TabGroupingSettings#getManualGroupOrder()}).
 */
@Service(Service.Level.APP)
@State(name = "TabGroupsGroupOrderSettings", storages = @Storage(value = "tabGroups.xml", roamingType = RoamingType.DISABLED))
public final class GroupOrderSettings implements PersistentStateComponent<GroupOrderSettings.State> {

    public static final class State {
        public GroupSorting sorting = GroupSorting.PROJECT_TREE;
        /** Pinned groups come before the others, whatever the sorting. */
        public boolean pinnedFirst = true;
    }

    private State state = new State();

    public static GroupOrderSettings getInstance() {
        return ApplicationManager.getApplication().getService(GroupOrderSettings.class);
    }

    public @NotNull GroupSorting getSorting() {
        return state.sorting;
    }

    public void setSorting(@NotNull GroupSorting sorting) {
        if (state.sorting == sorting) return;
        state.sorting = sorting;
        fireChanged();
    }

    public boolean isPinnedFirst() {
        return state.pinnedFirst;
    }

    public void setPinnedFirst(boolean pinnedFirst) {
        if (state.pinnedFirst == pinnedFirst) return;
        state.pinnedFirst = pinnedFirst;
        fireChanged();
    }

    /** The tree of every open project shows the new order. */
    private static void fireChanged() {
        for (Project project : ProjectManager.getInstance().getOpenProjects()) {
            project.getMessageBus().syncPublisher(TabGroupingListener.TOPIC).groupingChanged();
        }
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
