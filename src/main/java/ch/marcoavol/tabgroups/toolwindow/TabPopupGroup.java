package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The editor tab bar's context menu ({@code EditorTabPopupMenu}) for a tab in the tree, with some entries replaced by
 * our own: "Close All to the Left/Right" by "close all above/below", which follow the tree order within the tab's
 * group, and pin and split by actions on the tab the menu is opened on. The tab bar's own pin and split act on the tab
 * its menu is open on, and otherwise on the selected tab of the editor window, so in the tree always on the latter.
 * Everything else, including entries other plugins add, is passed through unchanged.
 */
final class TabPopupGroup extends ActionGroup implements DumbAware {

    private static final String CLOSE_EDITORS_GROUP = "CloseEditorsGroup";
    private static final Map<String, String> REPLACEMENTS = Map.of(
            "CloseAllToTheLeft", "TabGroups.CloseAbove",
            "CloseAllToTheRight", "TabGroups.CloseBelow",
            "PinActiveEditorTab", "TabGroups.PinTab",
            "SplitVertically", "TabGroups.SplitRight",
            "MoveTabRight", "TabGroups.SplitAndMoveRight",
            "SplitHorizontally", "TabGroups.SplitDown",
            "MoveTabDown", "TabGroups.SplitAndMoveDown");

    private final ActionGroup original;

    TabPopupGroup(@NotNull ActionGroup original) {
        this.original = original;
        setPopup(original.isPopup());
    }

    static @Nullable TabPopupGroup forTabBarMenu() {
        AnAction menu = ActionManager.getInstance().getAction("EditorTabPopupMenu");
        return menu instanceof ActionGroup group ? new TabPopupGroup(group) : null;
    }

    @Override
    public @NotNull AnAction @NotNull [] getChildren(@Nullable AnActionEvent e) {
        ActionManager actionManager = ActionManager.getInstance();
        List<AnAction> children = new ArrayList<>();
        for (AnAction child : original.getChildren(e)) {
            String id = actionManager.getId(child);
            String replacement = id != null ? REPLACEMENTS.get(id) : null;
            if (replacement != null) {
                AnAction ours = actionManager.getAction(replacement);
                if (ours != null) children.add(ours);
            } else if (CLOSE_EDITORS_GROUP.equals(id) && child instanceof ActionGroup group) {
                children.add(new TabPopupGroup(group));
            } else {
                children.add(child);
            }
        }
        return children.toArray(AnAction.EMPTY_ARRAY);
    }
}
