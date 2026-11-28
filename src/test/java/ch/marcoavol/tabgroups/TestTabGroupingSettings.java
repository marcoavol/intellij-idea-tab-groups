package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.EnumSet;

public class TestTabGroupingSettings extends BasePlatformTestCase {

    public void testRulesAreDisabledByDefault() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        assertTrue(settings.getEnabledRules().isEmpty());
    }

    public void testToggleRules() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        settings.setEnabled(GroupingRule.MODULE, true);
        settings.setEnabled(GroupingRule.PACKAGE, true);
        assertEquals(EnumSet.allOf(GroupingRule.class), settings.getEnabledRules());

        settings.setEnabled(GroupingRule.MODULE, false);
        assertEquals(EnumSet.of(GroupingRule.PACKAGE), settings.getEnabledRules());
        settings.setEnabled(GroupingRule.PACKAGE, false);
    }
}
