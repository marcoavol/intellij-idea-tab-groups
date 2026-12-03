package ch.marcoavol.tabgroups.changelist;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings.MoveChoice;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.ui.popup.ListPopup;
import org.jetbrains.annotations.NotNull;

import java.awt.Component;
import java.util.List;

/**
 * Asks what happens to the tabs of a changelist whose files were all moved to another one: <i>Keep Separate</i>,
 * <i>Replace</i> or <i>Add</i>, or the same in <i>Always…</i>, which also saves the answer in the settings
 * so that it is no longer asked. The answer applies to the tabs as they are when it is given (see {@link ChangelistTabs#moveTabs}).
 */
final class MovedTabsNotification {

    /** Sticky, so that it waits for an answer; same id as in plugin.xml. */
    private static final String GROUP = "Tab Groups Changelists";
    private static final List<MoveChoice> ANSWERS =
            List.of(MoveChoice.KEEP_SEPARATE, MoveChoice.REPLACE, MoveChoice.ADD);

    private MovedTabsNotification() {
    }

    static void show(@NotNull Project project, @NotNull String fromId, @NotNull String toId) {
        Notification notification = new Notification(GROUP, TabGroupsBundle.message("notification.title"),
                TabGroupsBundle.message("notification.allFilesMoved"), NotificationType.INFORMATION);
        for (MoveChoice answer : ANSWERS) {
            notification.addAction(NotificationAction.createSimpleExpiring(text(answer),
                    () -> ChangelistMoves.getInstance(project).apply(answer, fromId, toId)));
        }
        notification.addAction(NotificationAction.create(TabGroupsBundle.message("notification.always"),
                (event, shown) -> showAlways(event, shown, project, fromId, toId)));
        notification.notify(project);
    }

    /** The answers again, below the clicked <i>Always…</i>. */
    private static void showAlways(AnActionEvent event, Notification notification, Project project,
                                   String fromId, String toId) {
        DefaultActionGroup answers = new DefaultActionGroup();
        for (MoveChoice answer : ANSWERS) {
            answers.add(DumbAwareAction.create(text(answer), e -> {
                notification.expire();
                ChangelistTabsSettings.getInstance().setMoveChoice(answer);
                ChangelistMoves.getInstance(project).apply(answer, fromId, toId);
            }));
        }
        ListPopup popup = JBPopupFactory.getInstance().createActionGroupPopup(null, answers, event.getDataContext(),
                JBPopupFactory.ActionSelectionAid.MNEMONICS, false);
        Component link = event.getData(PlatformCoreDataKeys.CONTEXT_COMPONENT);
        if (link != null) popup.showUnderneathOf(link);
        else popup.showInBestPositionFor(event.getDataContext());
    }

    private static @NotNull String text(MoveChoice answer) {
        return switch (answer) {
            case KEEP_SEPARATE -> TabGroupsBundle.message("notification.keepTabsSeparate");
            case REPLACE -> TabGroupsBundle.message("notification.replaceTabs");
            case ADD -> TabGroupsBundle.message("notification.addTabs");
            case ASK -> throw new IllegalArgumentException("Asking is not an answer");
        };
    }
}
