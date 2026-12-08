package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.OrderSettings;
import ch.marcoavol.tabgroups.settings.Sorting;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * Sorting groups by hand, like {@link CustomTabOrder} sorts tabs. While the groups are sorted otherwise, the first
 * drag switches to {@link Sorting#CUSTOM}: the groups keep the order the tree shows, and a notification offers to
 * switch back. The custom order is that of the groups shown at the last drop; groups that were not shown then come
 * last when they are shown again.
 */
final class CustomGroupOrder {

    private CustomGroupOrder() {
    }

    /** @param root the root of the tree in which the group was dropped, with the groups in the order they are shown */
    static void sort(@NotNull Project project, @NotNull TabDrop.SortGroup sort, @NotNull TabTreeNode root) {
        TabGroupingSettings.getInstance(project).setCustomGroupOrder(sort.apply(root.getPinKeys()));
        OrderSettings settings = OrderSettings.getInstance();
        Sorting sorting = settings.getGroupSorting();
        if (sorting == Sorting.CUSTOM) return;
        settings.setGroupSorting(Sorting.CUSTOM);
        OrderNotification.switchedToCustom(project, "notification.groupOrderCustom", sorting,
                OrderSettings.getInstance()::setGroupSorting);
    }
}
