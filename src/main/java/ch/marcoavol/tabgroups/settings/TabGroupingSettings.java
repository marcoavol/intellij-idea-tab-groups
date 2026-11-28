package ch.marcoavol.tabgroups.settings;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.components.StoragePathMacros;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Set;

/** Per-project persisted state: which grouping rules are currently enabled. */
@Service(Service.Level.PROJECT)
@State(name = "TabGroupingSettings", storages = @Storage(StoragePathMacros.WORKSPACE_FILE))
public final class TabGroupingSettings implements PersistentStateComponent<TabGroupingSettings.State> {

    public static final class State {
        public boolean groupByModule = false;
        public boolean groupByPackage = false;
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
        };
    }

    public void setEnabled(@NotNull GroupingRule rule, boolean enabled) {
        if (isEnabled(rule) == enabled) return;
        switch (rule) {
            case MODULE -> state.groupByModule = enabled;
            case PACKAGE -> state.groupByPackage = enabled;
        }
        if (!project.isDisposed()) {
            project.getMessageBus().syncPublisher(TabGroupingListener.TOPIC).groupingChanged();
        }
    }

    public @NotNull Set<GroupingRule> getEnabledRules() {
        EnumSet<GroupingRule> rules = EnumSet.noneOf(GroupingRule.class);
        for (GroupingRule rule : GroupingRule.values()) {
            if (isEnabled(rule)) rules.add(rule);
        }
        return rules;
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
