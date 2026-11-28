package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/** "Flatten View" in the "Group By" popup; like in the TODO view, it only applies while grouping by package. */
public final class FlattenViewAction extends GroupByRuleToggleAction {
    public FlattenViewAction() {
        super(GroupingRule.FLATTEN);
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        super.update(e);
        Project project = e.getProject();
        e.getPresentation().setEnabled(project != null
                && TabGroupingSettings.getInstance(project).isEnabled(GroupingRule.PACKAGE));
    }
}
