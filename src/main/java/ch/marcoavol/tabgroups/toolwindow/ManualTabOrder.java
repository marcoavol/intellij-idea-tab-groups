package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.tree.TabDrop;
import com.intellij.ide.ui.UISettings;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * Sorting tabs by hand, as dragging a tab in the tab bar does it. While <i>Sort tabs alphabetically</i> is on, the
 * first drag turns it off: every editor window keeps the order it shows, and a notification offers to turn sorting
 * back on. With <i>Always keep tabs sorted</i>, tabs cannot be sorted by hand.
 */
final class ManualTabOrder {

    /** The notification group in {@code plugin.xml}, also for {@link ManualGroupOrder}. */
    static final String NOTIFICATION_GROUP = "Tab Groups";

    private ManualTabOrder() {
    }

    static boolean isAllowed() {
        UISettings settings = UISettings.getInstance();
        return !settings.getSortTabsAlphabetically() || !settings.getAlwaysKeepTabsAlphabeticallySorted();
    }

    static void sort(@NotNull Project project, @NotNull TabDrop.Sort sort) {
        if (!isAllowed()) return;
        UISettings settings = UISettings.getInstance();
        if (settings.getSortTabsAlphabetically()) {
            OpenTabs.keepShownOrder(project);
            setSortedAlphabetically(false);
            notifySortingTurnedOff(project);
        }
        OpenTabs.sort(sort);
    }

    private static void notifySortingTurnedOff(@NotNull Project project) {
        new Notification(NOTIFICATION_GROUP, TabGroupsBundle.message("notification.sortingTurnedOff"),
                NotificationType.INFORMATION)
                .addAction(NotificationAction.createSimpleExpiring(
                        TabGroupsBundle.message("notification.enableSorting"), () -> setSortedAlphabetically(true)))
                .notify(project);
    }

    private static void setSortedAlphabetically(boolean sorted) {
        UISettings settings = UISettings.getInstance();
        settings.setSortTabsAlphabetically(sorted);
        settings.fireUISettingsChanged();
    }
}
