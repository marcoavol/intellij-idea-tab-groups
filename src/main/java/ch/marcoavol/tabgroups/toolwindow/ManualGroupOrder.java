package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.GroupOrderSettings;
import ch.marcoavol.tabgroups.settings.GroupSorting;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * Sorting groups by hand, like {@link ManualTabOrder} sorts tabs. While the groups are sorted in project tree order
 * or by name, the first drag switches to <i>Manual</i>: the groups keep the order the tree shows, and a notification
 * offers to switch back. The manual order is that of the groups shown at the last drop; groups that were not shown
 * then come last when they are shown again.
 */
final class ManualGroupOrder {

    private ManualGroupOrder() {
    }

    /** @param root the root of the tree in which the group was dropped, with the groups in the order they are shown */
    static void sort(@NotNull Project project, @NotNull TabDrop.SortGroup sort, @NotNull TabTreeNode root) {
        TabGroupingSettings.getInstance(project).setManualGroupOrder(sort.apply(root.getPinKeys()));
        GroupOrderSettings settings = GroupOrderSettings.getInstance();
        GroupSorting previous = settings.getSorting();
        if (previous == GroupSorting.MANUAL) return;
        settings.setSorting(GroupSorting.MANUAL);
        notifySortingChanged(project, previous);
    }

    private static void notifySortingChanged(@NotNull Project project, @NotNull GroupSorting previous) {
        String restore = TabGroupsBundle.message(previous == GroupSorting.ALPHABETICAL
                ? "notification.restoreAlphabeticalGroupOrder" : "notification.restoreProjectTreeGroupOrder");
        new Notification(ManualTabOrder.NOTIFICATION_GROUP, TabGroupsBundle.message("notification.groupOrderManual"),
                NotificationType.INFORMATION)
                .addAction(NotificationAction.createSimpleExpiring(restore,
                        () -> GroupOrderSettings.getInstance().setSorting(previous)))
                .notify(project);
    }
}
