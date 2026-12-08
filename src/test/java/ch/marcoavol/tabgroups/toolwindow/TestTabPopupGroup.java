package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.ArrayList;
import java.util.List;

/**
 * The tab bar's context menu as the tree shows it for a tab: our "close above/below" in place of "to the left/right",
 * and our pin and split, which act on the clicked tab.
 */
public class TestTabPopupGroup extends BasePlatformTestCase {

    private static List<String> ids(ActionGroup group) {
        ActionManager actionManager = ActionManager.getInstance();
        List<String> ids = new ArrayList<>();
        for (AnAction child : group.getChildren(null)) {
            if (child instanceof TabPopupGroup nested) {
                ids.addAll(ids(nested));
            } else {
                ids.add(actionManager.getId(child));
            }
        }
        return ids;
    }

    private static AnAction action(String id) {
        AnAction action = ActionManager.getInstance().getAction(id);
        assertNotNull("action " + id + " is not registered", action);
        return action;
    }

    public void testTabBarMenuReplacesLeftAndRightWithAboveAndBelow() {
        TabPopupGroup menu = TabPopupGroup.forTabBarMenu();
        assertNotNull(menu);
        List<String> ids = ids(menu);
        assertContainsElements(ids, "TabGroups.CloseAbove", "TabGroups.CloseBelow");
        assertDoesntContain(ids, "CloseAllToTheLeft", "CloseAllToTheRight");
    }

    public void testTabBarMenuReplacesPinAndSplitWithActionsOnTheClickedTab() {
        TabPopupGroup menu = TabPopupGroup.forTabBarMenu();
        assertNotNull(menu);
        List<String> ids = ids(menu);
        assertContainsElements(ids, "TabGroups.PinTab", "TabGroups.SplitRight", "TabGroups.SplitAndMoveRight",
                "TabGroups.SplitDown", "TabGroups.SplitAndMoveDown");
        assertDoesntContain(ids, "PinActiveEditorTab", "SplitVertically", "MoveTabRight", "SplitHorizontally",
                "MoveTabDown");
    }

    public void testReplacementKeepsThePositionAndOtherEntries() {
        AnAction other = action("CloseAllEditors");
        DefaultActionGroup closeGroup = new DefaultActionGroup(action("CloseAllToTheLeft"), other,
                action("CloseAllToTheRight"));
        TabPopupGroup group = new TabPopupGroup(closeGroup);
        assertEquals(List.of("TabGroups.CloseAbove", "CloseAllEditors", "TabGroups.CloseBelow"), ids(group));
    }

    public void testCloseEditorsGroupIsWrappedSoItsEntriesAreReplacedToo() {
        ActionGroup closeEditors = (ActionGroup) action("CloseEditorsGroup");
        DefaultActionGroup menu = new DefaultActionGroup(closeEditors);
        AnAction[] children = new TabPopupGroup(menu).getChildren(null);
        assertEquals(1, children.length);
        assertInstanceOf(children[0], TabPopupGroup.class);
        assertEquals(closeEditors.isPopup(), children[0] instanceof ActionGroup group && group.isPopup());
    }
}
