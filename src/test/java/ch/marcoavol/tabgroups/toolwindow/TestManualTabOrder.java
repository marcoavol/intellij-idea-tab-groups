package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import java.util.List;

/**
 * {@link ManualTabOrder} and {@link OpenTabs#sort} against a real editor manager: a drop changes the IDE's own order
 * of the tabs, and while the tabs are sorted alphabetically, the first drop turns that off and keeps what was shown.
 */
public class TestManualTabOrder extends FileEditorManagerTestCase {

    /** Sets the Editor Tabs sorting for the test; it is restored afterwards. */
    private void sorting(boolean alphabetically, boolean alwaysKeepSorted) {
        UISettings settings = UISettings.getInstance();
        boolean wasAlphabetically = settings.getSortTabsAlphabetically();
        boolean wasAlwaysKeepSorted = settings.getAlwaysKeepTabsAlphabeticallySorted();
        settings.setSortTabsAlphabetically(alphabetically);
        settings.setAlwaysKeepTabsAlphabeticallySorted(alwaysKeepSorted);
        Disposer.register(getTestRootDisposable(), () -> {
            settings.setSortTabsAlphabetically(wasAlphabetically);
            settings.setAlwaysKeepTabsAlphabeticallySorted(wasAlwaysKeepSorted);
        });
    }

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

    private List<VirtualFile> tabBarOrder() {
        return manager.getCurrentWindow().getFileList();
    }

    public void testDropMovesTheTabInTheTabBar() {
        sorting(false, false);
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        VirtualFile c = open("c.txt");
        ManualTabOrder.sort(getProject(), new TabDrop.Sort(entry(c), entry(a), false));
        assertEquals(List.of(c, a, b), tabBarOrder());
        ManualTabOrder.sort(getProject(), new TabDrop.Sort(entry(c), entry(b), true));
        assertEquals(List.of(a, b, c), tabBarOrder());
    }

    public void testFirstDropTurnsAlphabeticalSortingOffAndKeepsTheShownOrder() {
        sorting(true, false);
        VirtualFile c = open("c.txt");
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        assertEquals(List.of(a, b, c), tabBarOrder());

        ManualTabOrder.sort(getProject(), new TabDrop.Sort(entry(c), entry(b), false));
        assertFalse(UISettings.getInstance().getSortTabsAlphabetically());
        assertEquals(List.of(a, c, b), tabBarOrder());
    }

    public void testTabsAlwaysKeptSortedCannotBeSortedByHand() {
        sorting(true, true);
        VirtualFile b = open("b.txt");
        VirtualFile a = open("a.txt");
        assertFalse(ManualTabOrder.isAllowed());

        ManualTabOrder.sort(getProject(), new TabDrop.Sort(entry(b), entry(a), false));
        assertTrue(UISettings.getInstance().getSortTabsAlphabetically());
        assertEquals(List.of(a, b), tabBarOrder());
    }
}
