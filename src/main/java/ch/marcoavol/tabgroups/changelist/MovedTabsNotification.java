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
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import org.jetbrains.annotations.NotNull;

import java.awt.Component;
import java.util.List;

/**
 * Asks what happens to the tabs of a changelist whose files were all moved to another one: <i>Add</i>,
 * <i>Replace</i> or <i>Keep Separate</i>, or the same in <i>Always…</i>, which also saves the answer in the settings
 * so that it is no longer asked. The answer applies to the tabs as they are when it is given (see {@link ChangelistTabs#moveTabs}).
 */
final class MovedTabsNotification {

    private static final List<MoveChoice> ANSWERS =
            List.of(MoveChoice.ADD, MoveChoice.REPLACE, MoveChoice.KEEP_SEPARATE);

    private MovedTabsNotification() {
    }

    static void show(@NotNull Project project, @NotNull LocalChangeList from, @NotNull LocalChangeList to) {
        String fromId = from.getId();
        String toId = to.getId();
        // The content is HTML.
        Notification notification = new Notification("Tab Groups", TabGroupsBundle.message("notification.allFilesMoved",
                StringUtil.escapeXmlEntities(from.getName()), StringUtil.escapeXmlEntities(to.getName())),
                NotificationType.INFORMATION);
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
            case ADD -> TabGroupsBundle.message("notification.addTabs");
            case REPLACE -> TabGroupsBundle.message("notification.replaceTabs");
            case KEEP_SEPARATE -> TabGroupsBundle.message("notification.keepTabsSeparate");
            case ASK -> throw new IllegalArgumentException("Asking is not an answer");
        };
    }
}
