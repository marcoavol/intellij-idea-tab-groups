package ch.marcoavol.tabgroups.changelist;

import junit.framework.TestCase;

import java.util.List;
import java.util.Set;

/** Saved tabs follow moved and renamed files and directories, and take the tabs of another snapshot. */
public class TestTabSnapshot extends TestCase {

    private static TabSnapshot snapshot(String... urls) {
        TabSnapshot.WindowTabs window = new TabSnapshot.WindowTabs();
        window.tabs.addAll(List.of(urls));
        window.pinnedTabs.add(urls[0]);
        window.selectedTab = urls[0];
        TabSnapshot snapshot = new TabSnapshot();
        snapshot.windows.add(window);
        return snapshot;
    }

    public void testMovedFileGetsTheNewUrl() {
        TabSnapshot snapshot = snapshot("file:///p/A.java", "file:///p/B.java");
        snapshot.moved("file:///p/A.java", "file:///q/A2.java");

        TabSnapshot.WindowTabs window = snapshot.windows.get(0);
        assertEquals(List.of("file:///q/A2.java", "file:///p/B.java"), window.tabs);
        assertEquals(Set.of("file:///q/A2.java"), window.pinnedTabs);
        assertEquals("file:///q/A2.java", window.selectedTab);
    }

    public void testFilesBelowAMovedDirectoryGetTheNewUrl() {
        TabSnapshot snapshot = snapshot("file:///p/sub/A.java", "file:///p/subway/B.java");
        snapshot.moved("file:///p/sub", "file:///p/renamed");

        assertEquals(List.of("file:///p/renamed/A.java", "file:///p/subway/B.java"), snapshot.windows.get(0).tabs);
    }

    public void testAddsTheTabsAfterTheOwnOnesWithoutDuplicates() {
        TabSnapshot snapshot = snapshot("file:///p/A.java", "file:///p/B.java");
        snapshot.pinnedGroups.add("|m:app");
        TabSnapshot added = snapshot("file:///p/C.java", "file:///p/A.java");
        added.pinnedGroups.add("|m:lib");
        snapshot.add(added);

        TabSnapshot.WindowTabs window = snapshot.windows.get(0);
        assertEquals(List.of("file:///p/A.java", "file:///p/B.java", "file:///p/C.java"), window.tabs);
        assertEquals(Set.of("file:///p/A.java", "file:///p/C.java"), window.pinnedTabs);
        assertEquals("keeps its selection", "file:///p/A.java", window.selectedTab);
        assertEquals(Set.of("|m:app", "|m:lib"), snapshot.pinnedGroups);
    }

    public void testAddsFurtherWindowsAndKeepsTheCurrentOne() {
        TabSnapshot snapshot = snapshot("file:///p/A.java");
        TabSnapshot added = snapshot("file:///p/B.java");
        added.windows.add(snapshot("file:///p/C.java").windows.get(0));
        added.currentWindow = 1;
        snapshot.add(added);

        assertEquals(2, snapshot.windows.size());
        assertEquals(List.of("file:///p/A.java", "file:///p/B.java"), snapshot.windows.get(0).tabs);
        assertEquals(List.of("file:///p/C.java"), snapshot.windows.get(1).tabs);
        assertEquals(0, snapshot.currentWindow);
    }

    public void testAddingToNoTabsTakesTheCurrentWindow() {
        TabSnapshot snapshot = new TabSnapshot();
        TabSnapshot added = snapshot("file:///p/A.java");
        added.windows.add(snapshot("file:///p/B.java").windows.get(0));
        added.currentWindow = 1;
        snapshot.add(added);

        assertEquals(1, snapshot.currentWindow);
        assertEquals("file:///p/B.java", snapshot.windows.get(1).selectedTab);
    }
}
