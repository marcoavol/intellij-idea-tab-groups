package ch.marcoavol.tabgroups.changelist;

import ch.marcoavol.tabgroups.EditorWindows;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;

import javax.swing.SwingConstants;
import java.util.List;
import java.util.Set;

/** Saving and restoring the open tabs against a real editor manager. */
public class TestTabSwitcher extends FileEditorManagerTestCase {

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        EditorWindows.awaitEditors(manager);
        return file;
    }

    /** Restores the snapshot and waits for the editors of its tabs, so that the next restore can close them. */
    private void restore(TabSnapshot snapshot) {
        TabSwitcher.restore(getProject(), snapshot);
        EditorWindows.awaitEditors(manager);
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

        restore(new TabSnapshot());
        assertEmpty(openFiles());

        restore(snapshot);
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

        restore(new TabSnapshot());
        assertEmpty(settings.getPinnedGroups());

        restore(snapshot);
        assertEquals(Set.of("|m:app"), settings.getPinnedGroups());
    }

    public void testSkipsDeletedFiles() throws Exception {
        VirtualFile a = open("A.txt");
        VirtualFile b = open("B.txt");
        TabSnapshot snapshot = TabSwitcher.capture(getProject());
        restore(new TabSnapshot());
        WriteAction.runAndWait(() -> b.delete(this));

        restore(snapshot);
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

            restore(snapshot);
            EditorWindow[] windows = manager.getWindows();
            assertEquals(2, windows.length);
            assertEquals(List.of(a), windows[0].getFileList());
            assertEquals(List.of(b), windows[1].getFileList());

            restore(new TabSnapshot());
            assertEquals("the splits go with their tabs", 1, manager.getWindows().length);
            restore(snapshot);
            assertEquals(List.of(a, b), manager.getWindows()[0].getFileList());
        } finally {
            EditorWindows.closeAllAndUnsplit(manager);
        }
    }
}
