package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.tree.Area;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.ide.scratch.ScratchFileService;
import com.intellij.ide.scratch.ScratchRootType;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.fileTypes.PlainTextLanguage;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import javax.swing.SwingConstants;
import java.util.List;

/** {@link OpenTabs} against a real editor manager: reading the tabs and acting on single tabs. */
public class TestOpenTabs extends FileEditorManagerTestCase {

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    private TabEntry entry(VirtualFile file) {
        return OpenTabs.collect(getProject()).stream().filter(entry -> entry.file().equals(file)).findFirst()
                .orElseThrow(() -> new AssertionError("no tab for " + file));
    }

    public void testNoOpenFilesGiveNoTabs() {
        assertEmpty(OpenTabs.collect(getProject()));
        assertNull(OpenTabs.findPreview(getProject()));
    }

    public void testTabsCarryNameModuleAndPackage() {
        VirtualFile file = open("com/example/notes.txt");
        TabEntry entry = entry(file);
        assertEquals("notes.txt", entry.name());
        assertEquals(getModule().getName(), entry.module());
        assertEquals("com.example", entry.directory());
        assertEquals('.', entry.directorySeparator());
        assertNull(entry.area());
        assertNull("one editor window needs no window level", entry.windowLabel());
        assertSame(manager.getCurrentWindow(), entry.window());
        assertFalse(entry.pinned());
        assertFalse(entry.preview());
    }

    /** Like the visible tab bar, also while it is hidden: only open tabs make a name non-unique. */
    public void testSameNameGetsDirectoryOnlyAmongOpenTabs() {
        UISettings settings = UISettings.getInstance();
        int placement = settings.getEditorTabPlacement();
        settings.setEditorTabPlacement(UISettings.TABS_NONE);
        try {
            myFixture.addFileToProject("other/notes.txt", "text"); // not opened
            VirtualFile first = open("com/example/notes.txt");
            assertEquals("notes.txt", entry(first).name());

            VirtualFile second = open("org/sample/notes.txt");
            String firstName = entry(first).name();
            String secondName = entry(second).name();
            assertFalse(firstName, firstName.equals("notes.txt"));
            assertFalse(secondName, secondName.equals("notes.txt"));
            assertFalse(firstName.equals(secondName));
        } finally {
            settings.setEditorTabPlacement(placement);
        }
    }

    public void testKnownExtensionCanBeHidden() {
        UISettings settings = UISettings.getInstance();
        boolean hide = settings.getHideKnownExtensionInTabs();
        settings.setHideKnownExtensionInTabs(true);
        try {
            assertEquals("notes", entry(open("com/example/notes.txt")).name());
        } finally {
            settings.setHideKnownExtensionInTabs(hide);
        }
    }

    public void testFileInSourceRootHasEmptyDirectory() {
        assertEquals("", entry(open("readme.txt")).directory());
    }

    public void testTabsAreListedInTabBarOrder() {
        VirtualFile first = open("b.txt");
        VirtualFile second = open("a.txt");
        List<Object> files = OpenTabs.collect(getProject()).stream().map(TabEntry::file).toList();
        assertEquals(List.of(first, second), files);
    }

    public void testSplitWindowsAreLabelled() {
        VirtualFile file = open("a.txt");
        EditorWindow primary = manager.getCurrentWindow();
        try {
            EditorWindow secondary = primary.split(SwingConstants.VERTICAL, true, file, false);
            assertNotNull(secondary);
            List<TabEntry> entries = OpenTabs.collect(getProject());
            assertEquals(2, entries.size());
            assertEquals(List.of(TabGroupsBundle.message("toolwindow.editorWindow", 1),
                            TabGroupsBundle.message("toolwindow.editorWindow", 2)),
                    entries.stream().map(TabEntry::windowLabel).toList());
            assertNotSame(entries.get(0).window(), entries.get(1).window());
        } finally {
            unsplitAll();
        }
    }

    /**
     * Closes the tabs of all editor windows, which also joins the windows again, and lets the IDE release their editors
     * before the test ends. Joining the windows with their tabs still open could leave the editor of a split unreleased
     * now and then, which failed the test.
     */
    private void unsplitAll() {
        for (EditorWindow window : manager.getWindows()) {
            for (VirtualFile file : window.getFileList()) window.closeFile(file);
        }
        manager.unsplitAllWindow();
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
    }

    private TabEntry entry(VirtualFile file, EditorWindow window) {
        return OpenTabs.collect(getProject()).stream()
                .filter(entry -> entry.file().equals(file) && entry.window() == window).findFirst()
                .orElseThrow(() -> new AssertionError("no tab for " + file + " in " + window));
    }

    public void testMovedTabIsOpenedInTheOtherEditorWindowAndKeepsItsPin() {
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        EditorWindow primary = manager.getCurrentWindow();
        try {
            EditorWindow secondary = primary.split(SwingConstants.VERTICAL, true, a, false);
            assertNotNull(secondary);
            primary.setFilePinned(b, true);

            OpenTabs.moveTo(getProject(), new TabDrop.MoveToWindow(List.of(entry(b, primary)), secondary));
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
            assertEquals(List.of(a), primary.getFileList());
            assertTrue(secondary.isFileOpen(b));
            assertTrue(secondary.isFilePinned(b));
            assertSame("the moved tab is selected", secondary, manager.getCurrentWindow());
            assertEquals(b, secondary.getSelectedFile());
        } finally {
            unsplitAll();
        }
    }

    public void testTabOpenInBothWindowsIsOnlyClosedInItsOwn() {
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        EditorWindow primary = manager.getCurrentWindow();
        try {
            EditorWindow secondary = primary.split(SwingConstants.VERTICAL, true, a, false);
            assertNotNull(secondary);
            OpenTabs.moveTo(getProject(), new TabDrop.MoveToWindow(List.of(entry(a, primary)), secondary));
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
            assertEquals(List.of(b), primary.getFileList());
            assertEquals(List.of(a), secondary.getFileList());
        } finally {
            unsplitAll();
        }
    }

    public void testFileIsOpenedInTheEditorWindowOfTheSelectedTab() {
        VirtualFile a = open("a.txt");
        EditorWindow primary = manager.getCurrentWindow();
        try {
            EditorWindow secondary = primary.split(SwingConstants.VERTICAL, true, a, false);
            assertNotNull(secondary);
            OpenTabs.select(entry(a, primary), false);
            OpenTabs.select(entry(a, secondary), false);
            VirtualFile b = open("b.txt");
            assertTrue(secondary.isFileOpen(b));
            assertFalse(primary.isFileOpen(b));
        } finally {
            unsplitAll();
        }
    }

    public void testEachEditorWindowShowsItsOwnTab() {
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        EditorWindow primary = manager.getCurrentWindow();
        try {
            EditorWindow secondary = primary.split(SwingConstants.VERTICAL, true, a, false);
            assertNotNull(secondary);
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
            assertTrue(OpenTabs.isShown(entry(b, primary)));
            assertFalse(OpenTabs.isShown(entry(a, primary)));
            assertTrue(OpenTabs.isShown(entry(a, secondary)));
        } finally {
            unsplitAll();
        }
    }

    public void testScratchFileIsInScratchesArea() throws Exception {
        VirtualFile scratch = ScratchRootType.getInstance().createScratchFile(getProject(), "scratch.txt",
                PlainTextLanguage.INSTANCE, "text", ScratchFileService.Option.create_new_always);
        assertNotNull(scratch);
        try {
            manager.openFile(scratch, true);
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
            TabEntry entry = entry(scratch);
            assertNull(entry.module());
            assertEquals(Area.SCRATCHES_AND_CONSOLES, entry.area());
            assertEquals(ScratchRootType.getInstance().getDisplayName(), entry.directory());
            assertEquals('/', entry.directorySeparator());
        } finally {
            manager.closeFile(scratch);
            WriteAction.runAndWait(() -> scratch.delete(this));
        }
    }

    public void testPinAndUnpin() {
        VirtualFile file = open("a.txt");
        OpenTabs.setPinned(entry(file), true);
        assertTrue(manager.getCurrentWindow().isFilePinned(file));
        assertTrue(entry(file).pinned());
        OpenTabs.setPinned(entry(file), false);
        assertFalse(entry(file).pinned());
    }

    public void testCloseClosesOnlyThatTab() {
        VirtualFile kept = open("a.txt");
        VirtualFile closed = open("b.txt");
        OpenTabs.close(entry(closed));
        assertFalse(manager.isFileOpen(closed));
        assertTrue(manager.isFileOpen(kept));
    }

    public void testPreviewIsFoundAndKeptOpen() {
        VirtualFile file = open("a.txt");
        EditorComposite composite = manager.getCurrentWindow().getComposite(file);
        assertNotNull(composite);
        composite.setPreview(true);
        assertTrue(entry(file).preview());
        assertSame(composite, OpenTabs.findPreview(getProject()));

        OpenTabs.keepOpen(entry(file));
        assertFalse(composite.isPreview());
        assertNull(OpenTabs.findPreview(getProject()));
    }

    public void testSelectMakesTheTabCurrent() {
        VirtualFile first = open("a.txt");
        VirtualFile second = open("b.txt");
        assertTrue(OpenTabs.isCurrent(getProject(), entry(second)));
        assertFalse(OpenTabs.isCurrent(getProject(), entry(first)));

        OpenTabs.select(entry(first), false);
        assertTrue(OpenTabs.isCurrent(getProject(), entry(first)));
        assertEquals(first, manager.getCurrentWindow().getSelectedFile());
    }

    public void testUnsavedChangesMarkTheTabModified() {
        VirtualFile file = open("a.txt");
        assertFalse(OpenTabs.isModified(entry(file)));
        Document document = FileDocumentManager.getInstance().getDocument(file);
        assertNotNull(document);
        try {
            WriteCommandAction.runWriteCommandAction(getProject(), () -> document.insertString(0, "changed "));
            // The text editor updates its "modified" flag in a later EDT event, not right on the change.
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
            assertTrue(OpenTabs.isModified(entry(file)));
        } finally {
            FileDocumentManager.getInstance().saveAllDocuments();
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        }
        assertFalse(OpenTabs.isModified(entry(file)));
    }

    public void testActionsOnAClosedTabDoNothing() {
        VirtualFile file = open("a.txt");
        TabEntry entry = entry(file);
        manager.closeFile(file);
        OpenTabs.setPinned(entry, true);
        OpenTabs.select(entry, false);
        OpenTabs.keepOpen(entry);
        OpenTabs.close(entry);
        assertFalse(OpenTabs.isModified(entry));
        assertFalse(manager.isFileOpen(file));
    }
}
