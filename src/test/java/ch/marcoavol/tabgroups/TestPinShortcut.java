package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.IdeEventQueue;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.KeyboardShortcut;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.keymap.Keymap;
import com.intellij.openapi.keymap.KeymapManager;
import com.intellij.openapi.keymap.impl.ActionProcessor;
import com.intellij.openapi.keymap.impl.IdeKeyEventDispatcher;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.event.KeyEvent;
import java.util.EnumSet;
import java.util.Set;

/**
 * A key press with the shortcut of the IDE's "Pin Active Tab", run through the IDE's own key handling: it pins and
 * unpins what is selected in the tree, although the IDE's action is enabled there too, and the active tab elsewhere.
 */
public class TestPinShortcut extends FileEditorManagerTestCase {

    private static final KeyStroke KEY = KeyStroke.getKeyStroke("control alt shift F12");

    @Override
    protected void tearDown() throws Exception {
        try {
            TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
            settings.unpinGroups(Set.copyOf(settings.getPinnedGroups()));
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    /** Assigns the shortcut to "Pin Active Tab" only, as in the keymap settings, until the end of the test. */
    private void assignShortcut() {
        Keymap keymap = KeymapManager.getInstance().getActiveKeymap();
        KeyboardShortcut shortcut = new KeyboardShortcut(KEY, null);
        keymap.addShortcut("PinActiveTab", shortcut);
        Disposer.register(getTestRootDisposable(), () -> keymap.removeShortcut("PinActiveTab", shortcut));
    }

    private void pressShortcut(SimpleDataContext.Builder data) {
        IdeKeyEventDispatcher dispatcher = IdeEventQueue.getInstance().getKeyEventDispatcher();
        JPanel source = new JPanel();
        KeyEvent event = new KeyEvent(source, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), KEY.getModifiers(),
                KEY.getKeyCode(), KeyEvent.CHAR_UNDEFINED);
        dispatcher.getContext().setInputEvent(event);
        dispatcher.getContext().setDataContext(data.add(CommonDataKeys.PROJECT, getProject()).build());
        try {
            dispatcher.updateCurrentContext(source, new KeyboardShortcut(KEY, null));
            assertTrue("no action ran", dispatcher.processAction(event, new ActionProcessor() {
            }));
        } finally {
            dispatcher.getContext().clear();
        }
    }

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    private TabEntry entry(VirtualFile file) {
        return OpenTabs.collect(getProject()).stream().filter(entry -> entry.file().equals(file)).findFirst()
                .orElseThrow();
    }

    /** The only directory group of the open tabs. */
    private TabTreeNode group() {
        return TabTreeBuilder.build(OpenTabs.collect(getProject()), EnumSet.of(GroupingRule.PACKAGE),
                TabGroupingSettings.getInstance(getProject()).getPinnedGroups()).getChildren().get(0);
    }

    /** The data of the tree for a selected tab, as far as pinning needs it. */
    private SimpleDataContext.Builder selected(VirtualFile file) {
        return SimpleDataContext.builder()
                .add(TabGroupsDataKeys.SELECTED_TAB, entry(file))
                .add(EditorWindow.DATA_KEY, manager.getCurrentWindow());
    }

    public void testPinsAndUnpinsTheTabSelectedInTheTree() {
        assignShortcut();
        VirtualFile selected = open("A.txt");
        VirtualFile active = open("B.txt");

        pressShortcut(selected(selected));
        assertTrue(entry(selected).pinned());
        assertFalse(entry(active).pinned());
        pressShortcut(selected(selected));
        assertFalse(entry(selected).pinned());
        assertFalse(entry(active).pinned());
    }

    public void testPinsAndUnpinsTheGroupSelectedInTheTree() {
        assignShortcut();
        VirtualFile file = open("a/A.txt");

        pressShortcut(SimpleDataContext.builder().add(TabGroupsDataKeys.SELECTED_GROUP, group()));
        assertTrue(group().isPinned());
        pressShortcut(SimpleDataContext.builder().add(TabGroupsDataKeys.SELECTED_GROUP, group()));
        assertFalse(group().isPinned());
        assertFalse(entry(file).pinned());
    }

    public void testPinsAndUnpinsTheActiveTabOutsideTheTree() {
        assignShortcut();
        VirtualFile other = open("A.txt");
        VirtualFile active = open("B.txt");

        pressShortcut(SimpleDataContext.builder());
        assertTrue(entry(active).pinned());
        assertFalse(entry(other).pinned());
        pressShortcut(SimpleDataContext.builder());
        assertFalse(entry(active).pinned());
    }
}
