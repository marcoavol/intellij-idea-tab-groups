package ch.marcoavol.tabgroups.changelist;

import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import javax.swing.SwingConstants;
import java.util.List;
import java.util.Set;

/** Saving and restoring the open tabs against a real editor manager. */
public class TestTabSwitcher extends FileEditorManagerTestCase {

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    private List<VirtualFile> openFiles() {
        return manager.getCurrentWindow() == null ? List.of() : manager.getCurrentWindow().getFileList();
    }

    public void testRestoresTabsInOrderWithPinAndSelection() {
        VirtualFile a = open("A.txt");
        VirtualFile b = open("B.txt");
        VirtualFile c = open("C.txt");
        EditorWindow window = manager.getCurrentWindow();
        window.setFilePinned(b, true);
        window.setSelectedComposite(a, false);
        List<VirtualFile> order = window.getFileList(); // pinned tabs may come first
        TabSnapshot snapshot = TabSwitcher.capture(getProject());

        TabSwitcher.restore(getProject(), new TabSnapshot());
        assertEmpty(openFiles());

        TabSwitcher.restore(getProject(), snapshot);
        window = manager.getCurrentWindow();
        assertEquals(order, window.getFileList());
        assertTrue(window.getComposite(b).isPinned());
        assertFalse(window.getComposite(c).isPinned());
        assertEquals(a, window.getSelectedFile());
    }

    public void testSwapsThePinnedGroups() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        open("A.txt");
        settings.setGroupPinned("|m:app", true);
        TabSnapshot snapshot = TabSwitcher.capture(getProject());
        assertEquals(Set.of("|m:app"), snapshot.pinnedGroups);

        TabSwitcher.restore(getProject(), new TabSnapshot());
        assertEmpty(settings.getPinnedGroups());

        TabSwitcher.restore(getProject(), snapshot);
        assertEquals(Set.of("|m:app"), settings.getPinnedGroups());
    }

    public void testSkipsDeletedFiles() throws Exception {
        VirtualFile a = open("A.txt");
        VirtualFile b = open("B.txt");
        TabSnapshot snapshot = TabSwitcher.capture(getProject());
        TabSwitcher.restore(getProject(), new TabSnapshot());
        WriteAction.runAndWait(() -> b.delete(this));

        TabSwitcher.restore(getProject(), snapshot);
        assertEquals(List.of(a), openFiles());
    }

    public void testKeepsSplitsAndPutsTheTabsOfMissingOnesInTheLast() {
        VirtualFile a = open("A.txt");
        VirtualFile b = myFixture.addFileToProject("B.txt", "text").getVirtualFile();
        try {
            EditorWindow secondary = manager.getCurrentWindow().split(SwingConstants.VERTICAL, true, b, false);
            assertNotNull(secondary);
            secondary.closeFile(a);
            TabSnapshot snapshot = TabSwitcher.capture(getProject());
            assertEquals(2, snapshot.windows.size());

            TabSwitcher.restore(getProject(), snapshot);
            EditorWindow[] windows = manager.getWindows();
            assertEquals(2, windows.length);
            assertEquals(List.of(a), windows[0].getFileList());
            assertEquals(List.of(b), windows[1].getFileList());

            TabSwitcher.restore(getProject(), new TabSnapshot());
            assertEquals("the splits go with their tabs", 1, manager.getWindows().length);
            TabSwitcher.restore(getProject(), snapshot);
            assertEquals(List.of(a, b), manager.getWindows()[0].getFileList());
        } finally {
            unsplitAll();
        }
    }

    /**
     * Closes the tabs of all editor windows, which also joins the windows again, and lets the IDE release their editors
     * before the test ends, as in {@code TestOpenTabs}: joining the windows with their tabs still open could leave the
     * editor of a split unreleased now and then.
     */
    private void unsplitAll() {
        for (EditorWindow window : manager.getWindows()) {
            for (VirtualFile file : window.getFileList()) window.closeFile(file);
        }
        manager.unsplitAllWindow();
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
    }
}
