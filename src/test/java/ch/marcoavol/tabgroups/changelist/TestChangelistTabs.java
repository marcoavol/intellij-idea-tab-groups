package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.ArrayList;
import java.util.List;

/**
 * The saved tabs are forgotten with the setting, follow moved files and go to another changelist with its files. The
 * tabs of the active changelist are the open ones (see {@link TestTabSwitcher}).
 */
public class TestChangelistTabs extends BasePlatformTestCase {

    private ChangelistTabsSettings settings;
    private ChangelistTabs tabs;
    private final List<LocalChangeList> addedChangelists = new ArrayList<>();

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        settings = ChangelistTabsSettings.getInstance();
        settings.setEnabled(true);
        tabs = ChangelistTabs.getInstance(getProject());
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            ChangeListManager changelists = ChangeListManager.getInstance(getProject());
            for (LocalChangeList list : addedChangelists) changelists.removeChangeList(list);
            settings.setEnabled(false);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private TabSnapshot save(String changelistId, String... urls) {
        TabSnapshot snapshot = new TabSnapshot();
        TabSnapshot.WindowTabs window = new TabSnapshot.WindowTabs();
        window.tabs.addAll(List.of(urls));
        snapshot.windows.add(window);
        tabs.getState().snapshots.put(changelistId, snapshot);
        return snapshot;
    }

    /** An inactive changelist. */
    private String addChangelist(String name) {
        LocalChangeList list = ChangeListManager.getInstance(getProject()).addChangeList(name, null);
        addedChangelists.add(list);
        return list.getId();
    }

    private boolean hasSavedTabs(String changelistId) {
        return tabs.getState().snapshots.containsKey(changelistId);
    }

    public void testForgetsOneChangelist() {
        save("one");
        save("two");
        tabs.forget("one");
        assertFalse(hasSavedTabs("one"));
        assertTrue(hasSavedTabs("two"));
    }

    public void testTurningTheSettingOffForgetsEverything() {
        save("one");
        settings.setEnabled(false);
        assertFalse(hasSavedTabs("one"));
    }

    /** Tabs saved before the setting was turned off in another project's window are not loaded. */
    public void testLoadsNothingWhileTheSettingIsOff() {
        ChangelistTabs.State state = new ChangelistTabs.State();
        state.snapshots.put("one", new TabSnapshot());
        settings.setEnabled(false);
        tabs.loadState(state);
        assertFalse(hasSavedTabs("one"));
    }

    public void testSavedTabsFollowARenamedFile() throws Exception {
        VirtualFile file = myFixture.addFileToProject("A.txt", "text").getVirtualFile();
        TabSnapshot snapshot = save("one", file.getUrl());
        WriteAction.runAndWait(() -> file.rename(this, "B.txt"));
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        assertEquals(List.of(file.getUrl()), snapshot.windows.get(0).tabs);
        assertTrue(file.getUrl().endsWith("/B.txt"));
    }

    public void testReplacesTheSavedTabsOfAnInactiveChangelist() {
        String from = addChangelist("from");
        String to = addChangelist("to");
        TabSnapshot moved = save(from, "file:///p/A.java");
        save(to, "file:///p/B.java");

        tabs.moveTabs(from, to, true);
        assertSame(moved, tabs.getState().snapshots.get(to));
        assertFalse("the emptied changelist no longer has them", hasSavedTabs(from));
    }

    public void testAddsToTheSavedTabsOfAnInactiveChangelist() {
        String from = addChangelist("from");
        String to = addChangelist("to");
        save(from, "file:///p/A.java");
        save(to, "file:///p/B.java");

        tabs.moveTabs(from, to, false);
        assertEquals(List.of("file:///p/B.java", "file:///p/A.java"),
                tabs.getState().snapshots.get(to).windows.get(0).tabs);
        assertFalse(hasSavedTabs(from));
    }

    public void testAddingToAChangelistWithoutSavedTabsGivesItTheTabs() {
        String from = addChangelist("from");
        String to = addChangelist("to");
        TabSnapshot moved = save(from, "file:///p/A.java");

        tabs.moveTabs(from, to, false);
        assertSame(moved, tabs.getState().snapshots.get(to));
    }

    /** So that the other changelist starts afresh, also if no tabs were ever saved for the emptied one. */
    public void testReplacingWithoutTabsToMoveLeavesTheOtherChangelistWithoutTabs() {
        String from = addChangelist("from");
        String to = addChangelist("to");
        save(to, "file:///p/B.java");

        tabs.moveTabs(from, to, true);
        assertFalse(tabs.hasTabs(to));
    }

    public void testAddingWithoutTabsToMoveKeepsTheTabsOfTheOtherChangelist() {
        String from = addChangelist("from");
        String to = addChangelist("to");
        save(to, "file:///p/B.java");

        tabs.moveTabs(from, to, false);
        assertEquals(List.of("file:///p/B.java"), tabs.getState().snapshots.get(to).windows.get(0).tabs);
    }

    public void testAnInactiveChangelistHasTabsIfSomeAreSaved() {
        String list = addChangelist("list");
        assertFalse("never saved", tabs.hasTabs(list));
        save(list);
        assertFalse("saved while no tab was open", tabs.hasTabs(list));
        save(list, "file:///p/A.java");
        assertTrue(tabs.hasTabs(list));
    }
}
