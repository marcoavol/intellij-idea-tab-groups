package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import java.util.List;

/** Switching the active changelist swaps the open tabs, unless the IDE switches only for a moment. */
public class TestChangelistListener extends FileEditorManagerTestCase {

    private LocalChangeList active;
    private LocalChangeList other;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        ChangelistTabsSettings.getInstance().setEnabled(true);
        ChangeListManager changelists = ChangeListManager.getInstance(getProject());
        active = changelists.getDefaultChangeList();
        other = changelists.addChangeList("Other", null);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            ChangeListManager.getInstance(getProject()).removeChangeList(other);
            ChangelistTabsSettings.getInstance().setEnabled(false);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    private void switchTo(LocalChangeList list, boolean automatic) {
        new ChangelistListener(getProject()).defaultListChanged(active, list, automatic);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
    }

    private List<VirtualFile> openFiles() {
        return manager.getCurrentWindow() == null ? List.of() : manager.getCurrentWindow().getFileList();
    }

    public void testSwitchingSwapsTheOpenTabs() {
        open("A.txt");
        switchTo(other, false);
        assertEmpty(openFiles());
        assertTrue(ChangelistTabs.getInstance(getProject()).getState().snapshots.containsKey(active.getId()));
    }

    /** E.g. while the checks before a commit or Create Patch run under the changelist of the commit. */
    public void testAutomaticSwitchKeepsTheOpenTabs() {
        VirtualFile a = open("A.txt");
        switchTo(other, true);
        assertEquals(List.of(a), openFiles());
        assertEmpty(ChangelistTabs.getInstance(getProject()).getState().snapshots.keySet());
    }
}
