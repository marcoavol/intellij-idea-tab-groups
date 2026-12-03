package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.EditorSplits;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.ui.ColorUtil;
import com.intellij.util.ui.JBUI;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import java.awt.Color;

/**
 * The marks of the shown tabs against a real editor manager: the current tab looks like an unfocused selection, so it
 * stays visible while a group is selected; the tabs that other editor windows show are marked more faintly.
 */
public class TestTabGroupsTree extends FileEditorManagerTestCase {

    private TabGroupsTree tree;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        ActionIconHandler actionIcons = new ActionIconHandler(getProject(), new TabCommands(() -> {}));
        FileColors fileColors = new FileColors(getProject(), getTestRootDisposable(), () -> {});
        tree = new TabGroupsTree(getProject(), new DefaultTreeModel(new DefaultMutableTreeNode()), actionIcons,
                fileColors);
    }

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    private TabEntry entry(VirtualFile file, EditorWindow window) {
        return OpenTabs.collect(getProject()).stream()
                .filter(entry -> entry.file().equals(file) && entry.window() == window).findFirst()
                .orElseThrow(() -> new AssertionError("no tab for " + file + " in " + window));
    }

    private static Color unfocusedSelection() {
        return JBUI.CurrentTheme.Tree.Selection.background(false);
    }

    public void testCurrentTabIsMarkedLikeAnUnfocusedSelection() {
        VirtualFile other = open("a.txt");
        VirtualFile current = open("b.txt");
        EditorWindow window = manager.getCurrentWindow();

        assertEquals(unfocusedSelection(), tree.shownTabMark(entry(current, window)));
        assertNull(tree.shownTabMark(entry(other, window)));
    }

    public void testTabsShownByOtherEditorWindowsAreMarkedMoreFaintly() {
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        EditorWindow primary = manager.getCurrentWindow();
        try {
            EditorWindow secondary = EditorSplits.split(primary, a);
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
            OpenTabs.select(entry(a, secondary), false);

            assertEquals(unfocusedSelection(), tree.shownTabMark(entry(a, secondary)));
            assertEquals(ColorUtil.withAlpha(unfocusedSelection(), 0.5), tree.shownTabMark(entry(b, primary)));
            assertNull(tree.shownTabMark(entry(a, primary)));
        } finally {
            EditorSplits.unsplitAll(manager);
        }
    }
}
