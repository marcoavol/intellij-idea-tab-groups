package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.settings.GroupingRule;

public final class GroupByPackageAction extends GroupByRuleToggleAction {
    public GroupByPackageAction() {
        super(GroupingRule.PACKAGE);
    }
}
