package ch.marcoavol.tabgroups.settings;

import com.intellij.ide.projectView.NodeSortKey;
import com.intellij.ide.projectView.ProjectView;
import com.intellij.ide.projectView.impl.ProjectViewPane;
import com.intellij.ide.ui.UISettings;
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
 * How the tabs and the groups are sorted in the tree, IDE-wide and independent of the Project view, which only gives
 * the first values (see {@link #takeOver}). Stored locally only (no settings sync); the custom order of the groups is
 * stored per project (see {@link TabGroupingSettings#getCustomGroupOrder()}), the custom order of the tabs is the tab
 * bar's own.
 */
@Service(Service.Level.APP)
@State(name = "TabGroupsOrderSettings", storages = @Storage(value = "tabGroups.xml", roamingType = RoamingType.DISABLED))
public final class OrderSettings implements PersistentStateComponent<OrderSettings.State> {

    public static final class State {
        /** Whether the first values were taken over from the Project view. */
        public boolean takenOver = false;
        public Sorting tabSorting = Sorting.NAME;
        /** <i>Folders Always on Top</i>: the tabs of a group come after its subgroups, otherwise before them. */
        public boolean foldersOnTop = true;
        /** Never {@link Sorting#TYPE}. */
        public Sorting groupSorting = Sorting.NAME;
        /** Pinned groups come before the others, whatever the sorting. */
        public boolean pinnedGroupsFirst = true;
    }

    private State state = new State();

    public static OrderSettings getInstance() {
        return ApplicationManager.getApplication().getService(OrderSettings.class);
    }

    /**
     * Takes over <i>Sort By</i> and <i>Folders Always on Top</i> of the project's Project view, the first time the
     * plugin starts with these settings; afterwards they are independent. After an update, the tabs keep the order of
     * the tab bar ({@link Sorting#CUSTOM}) if <i>Sort tabs alphabetically</i> was off, so that they stay as they were.
     * The groups take {@link Sorting#NAME} for <i>Type</i>, as they have no type.
     */
    public void takeOver(@NotNull Project project, boolean newInstallation) {
        ProjectView projectView = ProjectView.getInstance(project);
        takeOver(projectView.getSortKey(ProjectViewPane.ID), projectView.isFoldersAlwaysOnTop(ProjectViewPane.ID),
                newInstallation);
    }

    /** {@link #takeOver(Project, boolean)} with the Project view's settings given, as tests have no Project view. */
    void takeOver(@NotNull NodeSortKey sortKey, boolean foldersOnTop, boolean newInstallation) {
        if (state.takenOver) return;
        Sorting sorting = switch (sortKey) {
            case BY_NAME -> Sorting.NAME;
            case BY_TYPE -> Sorting.TYPE;
            case BY_TIME_DESCENDING -> Sorting.NEWEST_FIRST;
            case BY_TIME_ASCENDING -> Sorting.OLDEST_FIRST;
        };
        boolean tabBarOrder = !newInstallation && !UISettings.getInstance().getSortTabsAlphabetically();
        state.tabSorting = tabBarOrder ? Sorting.CUSTOM : sorting;
        state.groupSorting = sorting == Sorting.TYPE ? Sorting.NAME : sorting;
        state.foldersOnTop = foldersOnTop;
        state.takenOver = true;
        fireChanged();
    }

    public @NotNull Sorting getTabSorting() {
        return state.tabSorting;
    }

    public void setTabSorting(@NotNull Sorting sorting) {
        if (state.tabSorting == sorting) return;
        state.tabSorting = sorting;
        fireChanged();
    }

    public boolean isFoldersOnTop() {
        return state.foldersOnTop;
    }

    public void setFoldersOnTop(boolean foldersOnTop) {
        if (state.foldersOnTop == foldersOnTop) return;
        state.foldersOnTop = foldersOnTop;
        fireChanged();
    }

    public @NotNull Sorting getGroupSorting() {
        return state.groupSorting;
    }

    public void setGroupSorting(@NotNull Sorting sorting) {
        if (state.groupSorting == sorting) return;
        state.groupSorting = sorting;
        fireChanged();
    }

    public boolean isPinnedGroupsFirst() {
        return state.pinnedGroupsFirst;
    }

    public void setPinnedGroupsFirst(boolean pinnedGroupsFirst) {
        if (state.pinnedGroupsFirst == pinnedGroupsFirst) return;
        state.pinnedGroupsFirst = pinnedGroupsFirst;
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
