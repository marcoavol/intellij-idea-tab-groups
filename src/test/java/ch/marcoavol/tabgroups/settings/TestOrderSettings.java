package ch.marcoavol.tabgroups.settings;

import com.intellij.ide.projectView.NodeSortKey;
import com.intellij.ide.projectView.ProjectView;
import com.intellij.ide.projectView.impl.ProjectViewPane;
import com.intellij.ide.ui.UISettings;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

/**
 * The order settings are taken over from the Project view once: for the tabs of an update, the order of the tab bar
 * is kept if it was not sorted alphabetically.
 */
public class TestOrderSettings extends BasePlatformTestCase {

    private final OrderSettings settings = new OrderSettings();
    private boolean originalAlphabetically;
    private NodeSortKey originalSortKey;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        originalAlphabetically = UISettings.getInstance().getSortTabsAlphabetically();
        originalSortKey = projectView().getSortKey(ProjectViewPane.ID);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            UISettings.getInstance().setSortTabsAlphabetically(originalAlphabetically);
            projectView().setSortKey(ProjectViewPane.ID, originalSortKey);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private ProjectView projectView() {
        return ProjectView.getInstance(getProject());
    }

    public void testNewInstallationTakesOverTheProjectView() {
        projectView().setSortKey(ProjectViewPane.ID, NodeSortKey.BY_TIME_DESCENDING);
        UISettings.getInstance().setSortTabsAlphabetically(false);
        settings.takeOver(getProject(), true);
        assertEquals(Sorting.NEWEST_FIRST, settings.getTabSorting());
        assertEquals(Sorting.NEWEST_FIRST, settings.getGroupSorting());
        assertEquals(projectView().isFoldersAlwaysOnTop(ProjectViewPane.ID), settings.isFoldersOnTop());
    }

    /** Groups have no type, so they are sorted by name instead. */
    public void testGroupsAreSortedByNameForType() {
        projectView().setSortKey(ProjectViewPane.ID, NodeSortKey.BY_TYPE);
        settings.takeOver(getProject(), true);
        assertEquals(Sorting.TYPE, settings.getTabSorting());
        assertEquals(Sorting.NAME, settings.getGroupSorting());
    }

    public void testUpdateKeepsTheTabBarOrderUnlessTabsWereSortedAlphabetically() {
        projectView().setSortKey(ProjectViewPane.ID, NodeSortKey.BY_NAME);
        UISettings.getInstance().setSortTabsAlphabetically(false);
        settings.takeOver(getProject(), false);
        assertEquals(Sorting.CUSTOM, settings.getTabSorting());
        assertEquals(Sorting.NAME, settings.getGroupSorting());

        OrderSettings sorted = new OrderSettings();
        UISettings.getInstance().setSortTabsAlphabetically(true);
        sorted.takeOver(getProject(), false);
        assertEquals(Sorting.NAME, sorted.getTabSorting());
    }

    public void testSettingsAreTakenOverOnlyOnce() {
        settings.takeOver(getProject(), true);
        settings.setTabSorting(Sorting.OLDEST_FIRST);
        projectView().setSortKey(ProjectViewPane.ID, NodeSortKey.BY_TYPE);
        settings.takeOver(getProject(), true);
        assertEquals(Sorting.OLDEST_FIRST, settings.getTabSorting());
    }

    public void testTabsAndGroupsAreSortedByNameWithFoldersOnTopAndPinnedGroupsFirstByDefault() {
        assertEquals(Sorting.NAME, settings.getTabSorting());
        assertEquals(Sorting.NAME, settings.getGroupSorting());
        assertTrue(settings.isFoldersOnTop());
        assertTrue(settings.isPinnedGroupsFirst());
    }
}
