package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.OrderSettings;
import ch.marcoavol.tabgroups.settings.Sorting;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * Sorting tabs by hand, as dragging a tab in the tab bar does it: the custom order of the tabs is the tab bar's own.
 * While the tabs are sorted otherwise, the first drag switches to {@link Sorting#CUSTOM}: every editor window takes
 * the order the tree shows, and a notification offers to switch back. A drag also turns off the tab bar's <i>Sort tabs
 * alphabetically</i>, as in the tab bar; with <i>Always keep tabs sorted</i>, tabs cannot be sorted by hand.
 */
final class CustomTabOrder {

    private CustomTabOrder() {
    }

    static boolean isAllowed() {
        UISettings settings = UISettings.getInstance();
        return !settings.getSortTabsAlphabetically() || !settings.getAlwaysKeepTabsAlphabeticallySorted();
    }

    /** @param root the root of the tree in which the tab was dropped, with the tabs in the order they are shown */
    static void sort(@NotNull Project project, @NotNull TabDrop.Sort sort, @NotNull TabTreeNode root) {
        if (!isAllowed()) return;
        OrderSettings settings = OrderSettings.getInstance();
        Sorting sorting = settings.getTabSorting();
        boolean sortedAlphabetically = UISettings.getInstance().getSortTabsAlphabetically();
        if (sorting != Sorting.CUSTOM || sortedAlphabetically) OpenTabs.arrange(root.getEntries());
        if (sortedAlphabetically) setSortedAlphabetically(false);
        OpenTabs.sort(sort);
        if (sorting != Sorting.CUSTOM) {
            settings.setTabSorting(Sorting.CUSTOM);
            OrderNotification.switchedToCustom(project, "notification.tabOrderCustom", sorting,
                    OrderSettings.getInstance()::setTabSorting);
        } else if (sortedAlphabetically) {
            OrderNotification.show(project, "notification.sortingTurnedOff",
                    TabGroupsBundle.message("notification.enableSorting"), () -> setSortedAlphabetically(true));
        }
    }

    private static void setSortedAlphabetically(boolean sorted) {
        UISettings settings = UISettings.getInstance();
        settings.setSortTabsAlphabetically(sorted);
        settings.fireUISettingsChanged();
    }
}
