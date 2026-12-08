package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.Sorting;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.PropertyKey;

import java.util.function.Consumer;

/**
 * Tells that a drag changed how the tabs or groups are ordered, so that the dragged ones keep their place, and offers
 * to undo that, like the tab bar does when a drag turns off <i>Sort tabs alphabetically</i>.
 */
final class OrderNotification {

    /** The notification group in {@code plugin.xml}. */
    private static final String GROUP = "Tab Groups";

    private OrderNotification() {
    }

    /** Tells that a drag switched from {@code sorting} to the custom order, and offers to restore {@code sorting}. */
    static void switchedToCustom(@NotNull Project project,
                                 @NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String messageKey,
                                 @NotNull Sorting sorting, @NotNull Consumer<Sorting> restore) {
        show(project, messageKey, TabGroupsBundle.message("notification.restoreSorting",
                TabGroupsBundle.message(sorting.textKey())), () -> restore.accept(sorting));
    }

    static void show(@NotNull Project project,
                     @NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String messageKey,
                     @NotNull String undoText, @NotNull Runnable undo) {
        new Notification(GROUP, TabGroupsBundle.message(messageKey), NotificationType.INFORMATION)
                .addAction(NotificationAction.createSimpleExpiring(undoText, undo))
                .notify(project);
    }
}
