package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.actionSystem.ToggleAction;
import org.jetbrains.annotations.NotNull;

/** Checkbox entry in the "Group Tabs By" popup that toggles one {@link GroupingRule}. */
abstract class GroupByRuleToggleAction extends ToggleAction implements DumbAware {

    private final GroupingRule rule;

    protected GroupByRuleToggleAction(@NotNull GroupingRule rule) {
        this.rule = rule;
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        super.update(e);
        e.getPresentation().setEnabledAndVisible(e.getProject() != null);
    }

    @Override
    public boolean isSelected(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        return project != null && TabGroupingSettings.getInstance(project).isEnabled(rule);
    }

    @Override
    public void setSelected(@NotNull AnActionEvent e, boolean state) {
        Project project = e.getProject();
        if (project != null) {
            TabGroupingSettings.getInstance(project).setEnabled(rule, state);
        }
    }
}
