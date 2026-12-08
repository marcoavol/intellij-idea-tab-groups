package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.OrderSettings;
import ch.marcoavol.tabgroups.settings.Sorting;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabOrder;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.notification.Notification;
import com.intellij.notification.Notifications;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * {@link CustomTabOrder} and {@link OpenTabs#sort} against a real editor manager: a drop changes the IDE's own order
 * of the tabs. While the tabs are sorted otherwise, the first drop switches to the custom order and keeps what the
 * tree showed; while the tab bar sorts them alphabetically, it turns that off and keeps what was shown.
 */
public class TestCustomTabOrder extends FileEditorManagerTestCase {

    private final List<Notification> notifications = new ArrayList<>();

    @Override
    public void setUp() throws Exception {
        super.setUp();
        getProject().getMessageBus().connect(getTestRootDisposable())
                .subscribe(Notifications.TOPIC, new Notifications() {
                    @Override
                    public void notify(Notification notification) {
                        notifications.add(notification);
                    }
                });
    }

    @Override
    public void tearDown() throws Exception {
        try {
            OrderSettings.getInstance().loadState(new OrderSettings.State());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    /** Sets the order of the tabs for the test; the Editor Tabs sorting is restored afterwards. */
    private void sorting(Sorting sorting, boolean alphabetically, boolean alwaysKeepSorted) {
        OrderSettings.getInstance().setTabSorting(sorting);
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

    /** Drops the tab in the tree as the tool window shows it, without groups: sorted by name or in the tab bar's order. */
    private void drop(VirtualFile source, VirtualFile target, boolean after) {
        boolean sorted = OrderSettings.getInstance().getTabSorting() != Sorting.CUSTOM
                || UISettings.getInstance().getSortTabsAlphabetically();
        TabTreeNode root = TabTreeBuilder.build(OpenTabs.collect(getProject()), EnumSet.noneOf(GroupingRule.class),
                Set.of(), new TabOrder(sorted ? Sorting.NAME : Sorting.CUSTOM, true, true));
        CustomTabOrder.sort(getProject(), new TabDrop.Sort(entry(source), entry(target), after), root);
    }

    private List<VirtualFile> tabBarOrder() {
        return manager.getCurrentWindow().getFileList();
    }

    public void testDropMovesTheTabInTheTabBar() {
        sorting(Sorting.CUSTOM, false, false);
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        VirtualFile c = open("c.txt");
        drop(c, a, false);
        assertEquals(List.of(c, a, b), tabBarOrder());
        drop(c, b, true);
        assertEquals(List.of(a, b, c), tabBarOrder());
        assertTrue(notifications.isEmpty());
    }

    public void testFirstDropOfSortedTabsSwitchesToCustomAndKeepsTheShownOrder() {
        sorting(Sorting.NAME, false, false);
        VirtualFile c = open("c.txt");
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        assertEquals("the tab bar's own order", List.of(c, a, b), tabBarOrder());

        drop(c, b, false);
        assertEquals("the tree's order, with the dropped tab", List.of(a, c, b), tabBarOrder());
        assertEquals(Sorting.CUSTOM, OrderSettings.getInstance().getTabSorting());

        Notification notification = notifications.getFirst();
        AnAction restore = notification.getActions().getFirst();
        assertEquals(TabGroupsBundle.message("notification.restoreSorting",
                TabGroupsBundle.message(Sorting.NAME.textKey())), restore.getTemplatePresentation().getText());
        Notification.fire(notification, restore, null);
        assertEquals(Sorting.NAME, OrderSettings.getInstance().getTabSorting());
    }

    public void testFirstDropTurnsAlphabeticalSortingOffAndKeepsTheShownOrder() {
        sorting(Sorting.CUSTOM, true, false);
        VirtualFile c = open("c.txt");
        VirtualFile a = open("a.txt");
        VirtualFile b = open("b.txt");
        assertEquals(List.of(a, b, c), tabBarOrder());

        drop(c, b, false);
        assertFalse(UISettings.getInstance().getSortTabsAlphabetically());
        assertEquals(List.of(a, c, b), tabBarOrder());
        assertEquals(1, notifications.size());
    }

    public void testTabsAlwaysKeptSortedCannotBeSortedByHand() {
        sorting(Sorting.NAME, true, true);
        VirtualFile b = open("b.txt");
        VirtualFile a = open("a.txt");
        assertFalse(CustomTabOrder.isAllowed());

        drop(b, a, false);
        assertTrue(UISettings.getInstance().getSortTabsAlphabetically());
        assertEquals(Sorting.NAME, OrderSettings.getInstance().getTabSorting());
        assertEquals(List.of(a, b), tabBarOrder());
    }
}
