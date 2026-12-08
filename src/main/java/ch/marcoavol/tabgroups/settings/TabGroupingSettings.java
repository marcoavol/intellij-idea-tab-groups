package ch.marcoavol.tabgroups.settings;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.components.StoragePathMacros;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Per-project persisted state, kept locally in the workspace file: which grouping rules are enabled, which
 * groups are pinned and in which order manually sorted groups are.
 */
@Service(Service.Level.PROJECT)
@State(name = "TabGroupingSettings", storages = @Storage(StoragePathMacros.WORKSPACE_FILE))
public final class TabGroupingSettings implements PersistentStateComponent<TabGroupingSettings.State> {

    public static final class State {
        public boolean groupByModule = false;
        public boolean groupByPackage = false;
        /** Packages and directories as one flat level instead of nested, like "Flatten View" in the TODO view. */
        public boolean flattenView = false;
        /** Pin keys of the pinned groups (see {@code TabTreeNode.getPinKey()}). */
        public Set<String> pinnedGroups = new LinkedHashSet<>();
        /** Pin keys of the groups in their manual order (see {@link GroupSorting#MANUAL}). */
        public List<String> manualGroupOrder = new ArrayList<>();
    }

    private final Project project;
    private State state = new State();

    public TabGroupingSettings(@NotNull Project project) {
        this.project = project;
    }

    public static TabGroupingSettings getInstance(@NotNull Project project) {
        return project.getService(TabGroupingSettings.class);
    }

    public boolean isEnabled(@NotNull GroupingRule rule) {
        return switch (rule) {
            case MODULE -> state.groupByModule;
            case PACKAGE -> state.groupByPackage;
            case FLATTEN -> state.flattenView;
        };
    }

    public void setEnabled(@NotNull GroupingRule rule, boolean enabled) {
        if (isEnabled(rule) == enabled) return;
        switch (rule) {
            case MODULE -> state.groupByModule = enabled;
            case PACKAGE -> state.groupByPackage = enabled;
            case FLATTEN -> state.flattenView = enabled;
        }
        fireChanged();
    }

    public @NotNull Set<GroupingRule> getEnabledRules() {
        EnumSet<GroupingRule> rules = EnumSet.noneOf(GroupingRule.class);
        for (GroupingRule rule : GroupingRule.values()) {
            if (isEnabled(rule)) rules.add(rule);
        }
        return rules;
    }

    public boolean isGroupPinned(@NotNull String pinKey) {
        return state.pinnedGroups.contains(pinKey);
    }

    public void setGroupPinned(@NotNull String pinKey, boolean pinned) {
        boolean changed = pinned ? state.pinnedGroups.add(pinKey) : state.pinnedGroups.remove(pinKey);
        if (changed) fireChanged();
    }

    /** Unpins the given groups, e.g. once they are empty. */
    public void unpinGroups(@NotNull Set<String> pinKeys) {
        if (state.pinnedGroups.removeAll(pinKeys)) fireChanged();
    }

    /** Replaces the pinned groups, e.g. with those saved for a changelist. */
    public void setPinnedGroups(@NotNull Set<String> pinKeys) {
        if (state.pinnedGroups.equals(pinKeys)) return;
        state.pinnedGroups = new LinkedHashSet<>(pinKeys);
        fireChanged();
    }

    public @NotNull Set<String> getPinnedGroups() {
        return Collections.unmodifiableSet(state.pinnedGroups);
    }

    /** Pin keys of the groups in their manual order, as the groups were shown at the last drop. */
    public @NotNull List<String> getManualGroupOrder() {
        return Collections.unmodifiableList(state.manualGroupOrder);
    }

    public void setManualGroupOrder(@NotNull List<String> pinKeys) {
        if (state.manualGroupOrder.equals(pinKeys)) return;
        state.manualGroupOrder = new ArrayList<>(pinKeys);
        fireChanged();
    }

    private void fireChanged() {
        if (!project.isDisposed()) {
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
