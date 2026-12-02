package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.List;

/** The saved tabs are forgotten with the setting and follow moved files. */
public class TestChangelistTabs extends BasePlatformTestCase {

    private ChangelistTabsSettings settings;
    private ChangelistTabs tabs;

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
}
