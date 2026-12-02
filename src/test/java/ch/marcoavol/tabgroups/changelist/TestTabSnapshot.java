package ch.marcoavol.tabgroups.changelist;

import junit.framework.TestCase;

import java.util.List;
import java.util.Set;

/** Saved tabs follow moved and renamed files and directories. */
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
}
