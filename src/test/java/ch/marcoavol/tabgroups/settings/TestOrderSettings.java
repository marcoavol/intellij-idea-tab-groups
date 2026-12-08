package ch.marcoavol.tabgroups.settings;

import com.intellij.ide.projectView.NodeSortKey;
import com.intellij.ide.ui.UISettings;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

/**
 * The order settings are taken over from the Project view once: for the tabs of an update, the order of the tab bar
 * is kept if it was not sorted alphabetically.
 */
public class TestOrderSettings extends BasePlatformTestCase {

    private final OrderSettings settings = new OrderSettings();
    private boolean originalAlphabetically;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        originalAlphabetically = UISettings.getInstance().getSortTabsAlphabetically();
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            UISettings.getInstance().setSortTabsAlphabetically(originalAlphabetically);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testNewInstallationTakesOverTheProjectView() {
        UISettings.getInstance().setSortTabsAlphabetically(false);
        settings.takeOver(NodeSortKey.BY_TIME_DESCENDING, false, true);
        assertEquals(Sorting.NEWEST_FIRST, settings.getTabSorting());
        assertEquals(Sorting.NEWEST_FIRST, settings.getGroupSorting());
        assertFalse(settings.isFoldersOnTop());
    }

    /** Groups have no type, so they are sorted by name instead. */
    public void testGroupsAreSortedByNameForType() {
        settings.takeOver(NodeSortKey.BY_TYPE, true, true);
        assertEquals(Sorting.TYPE, settings.getTabSorting());
        assertEquals(Sorting.NAME, settings.getGroupSorting());
    }

    public void testUpdateKeepsTheTabBarOrderUnlessTabsWereSortedAlphabetically() {
        UISettings.getInstance().setSortTabsAlphabetically(false);
        settings.takeOver(NodeSortKey.BY_NAME, true, false);
        assertEquals(Sorting.CUSTOM, settings.getTabSorting());
        assertEquals(Sorting.NAME, settings.getGroupSorting());

        OrderSettings sorted = new OrderSettings();
        UISettings.getInstance().setSortTabsAlphabetically(true);
        sorted.takeOver(NodeSortKey.BY_NAME, true, false);
        assertEquals(Sorting.NAME, sorted.getTabSorting());
    }

    public void testSettingsAreTakenOverOnlyOnce() {
        settings.takeOver(NodeSortKey.BY_NAME, true, true);
        settings.setTabSorting(Sorting.OLDEST_FIRST);
        settings.takeOver(NodeSortKey.BY_TYPE, false, true);
        assertEquals(Sorting.OLDEST_FIRST, settings.getTabSorting());
        assertTrue(settings.isFoldersOnTop());
    }

    /** The real Project view of a test project sorts by name with folders on top. */
    public void testProjectViewOfTheProjectIsRead() {
        settings.takeOver(getProject(), true);
        assertEquals(Sorting.NAME, settings.getTabSorting());
        assertEquals(Sorting.NAME, settings.getGroupSorting());
    }

    public void testTabsAndGroupsAreSortedByNameWithFoldersOnTopAndPinnedGroupsFirstByDefault() {
        assertEquals(Sorting.NAME, settings.getTabSorting());
        assertEquals(Sorting.NAME, settings.getGroupSorting());
        assertTrue(settings.isFoldersOnTop());
        assertTrue(settings.isPinnedGroupsFirst());
    }
}
