package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingListener;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.EnumSet;
import java.util.Set;

public class TestTabGroupingSettings extends BasePlatformTestCase {

    public void testRulesAreDisabledByDefault() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        assertTrue(settings.getEnabledRules().isEmpty());
    }

    public void testToggleRules() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        settings.setEnabled(GroupingRule.MODULE, true);
        settings.setEnabled(GroupingRule.PACKAGE, true);
        assertEquals(EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE), settings.getEnabledRules());

        settings.setEnabled(GroupingRule.MODULE, false);
        assertEquals(EnumSet.of(GroupingRule.PACKAGE), settings.getEnabledRules());
        settings.setEnabled(GroupingRule.PACKAGE, false);
    }

    public void testFlattenViewIsOffByDefaultAndCanBeToggled() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        assertFalse(settings.isEnabled(GroupingRule.FLATTEN));
        settings.setEnabled(GroupingRule.FLATTEN, true);
        assertEquals(EnumSet.of(GroupingRule.FLATTEN), settings.getEnabledRules());
        settings.setEnabled(GroupingRule.FLATTEN, false);
    }

    public void testNoGroupIsPinnedByDefault() {
        assertTrue(TabGroupingSettings.getInstance(getProject()).getPinnedGroups().isEmpty());
    }

    public void testPinAndUnpinGroups() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        settings.setGroupPinned("|m:app", true);
        settings.setGroupPinned("|m:app|d:pkg", true);
        settings.setGroupPinned("|m:lib", true);
        assertTrue(settings.isGroupPinned("|m:app"));
        assertEquals(Set.of("|m:app", "|m:app|d:pkg", "|m:lib"), settings.getPinnedGroups());

        settings.setGroupPinned("|m:app", false);
        assertFalse(settings.isGroupPinned("|m:app"));

        settings.unpinGroups(Set.of("|m:app|d:pkg", "|m:other"));
        assertEquals(Set.of("|m:lib"), settings.getPinnedGroups());
        settings.unpinGroups(Set.of("|m:lib"));
    }

    public void testPinningFiresGroupingChanged() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        int[] events = {0};
        getProject().getMessageBus().connect(getTestRootDisposable())
                .subscribe(TabGroupingListener.TOPIC, () -> events[0]++);
        settings.setGroupPinned("|m:app", true);
        settings.setGroupPinned("|m:app", true); // no change, no event
        settings.setGroupPinned("|m:app", false);
        assertEquals(2, events[0]);
    }
}
