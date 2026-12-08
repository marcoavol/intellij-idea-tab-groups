package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.GroupOrderSettings;
import ch.marcoavol.tabgroups.settings.GroupSorting;
import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.notification.Notification;
import com.intellij.notification.Notifications;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * {@link ManualGroupOrder}: a drop stores the order of the groups, and while they are sorted otherwise, the first drop
 * switches to manual order and offers to switch back, like {@link ManualTabOrder} does for the tabs.
 */
public class TestManualGroupOrder extends BasePlatformTestCase {

    /** The groups "app", "lib" and "tools" (no module), shown in this order. */
    private static final TabTreeNode ROOT = TabTreeBuilder.build(List.of(
            new TabEntry("a", "w", null, "A.java", "app", "", false, false),
            new TabEntry("l", "w", null, "L.java", "lib", "", false, false),
            new TabEntry("t", "w", null, "T.java", null, "", false, false)), EnumSet.of(GroupingRule.MODULE));

    private static final TabDrop.SortGroup APP_AFTER_LIB = new TabDrop.SortGroup("|m:app", "|m:lib", true);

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
            GroupOrderSettings.getInstance().setSorting(GroupSorting.PROJECT_TREE);
            TabGroupingSettings.getInstance(getProject()).setManualGroupOrder(List.of());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private List<String> manualOrder() {
        return TabGroupingSettings.getInstance(getProject()).getManualGroupOrder();
    }

    public void testFirstDropSwitchesToManualOrderAndKeepsTheShownOrder() {
        ManualGroupOrder.sort(getProject(), APP_AFTER_LIB, ROOT);
        assertEquals(GroupSorting.MANUAL, GroupOrderSettings.getInstance().getSorting());
        assertEquals(List.of("|m:lib", "|m:app", "|m:" + TabTreeBuilder.NO_MODULE), manualOrder());
        assertEquals(1, notifications.size());
    }

    public void testNotificationRestoresTheOrderBefore() {
        GroupOrderSettings.getInstance().setSorting(GroupSorting.ALPHABETICAL);
        ManualGroupOrder.sort(getProject(), APP_AFTER_LIB, ROOT);
        Notification notification = notifications.getFirst();
        AnAction restore = notification.getActions().getFirst();
        assertEquals(TabGroupsBundle.message("notification.restoreAlphabeticalGroupOrder"),
                restore.getTemplatePresentation().getText());

        Notification.fire(notification, restore, null);
        assertEquals(GroupSorting.ALPHABETICAL, GroupOrderSettings.getInstance().getSorting());
    }

    public void testDropInManualOrderOnlyStoresTheOrder() {
        GroupOrderSettings.getInstance().setSorting(GroupSorting.MANUAL);
        ManualGroupOrder.sort(getProject(), APP_AFTER_LIB, ROOT);
        assertEquals(GroupSorting.MANUAL, GroupOrderSettings.getInstance().getSorting());
        assertEquals(List.of("|m:lib", "|m:app", "|m:" + TabTreeBuilder.NO_MODULE), manualOrder());
        assertTrue(notifications.isEmpty());
    }
}
