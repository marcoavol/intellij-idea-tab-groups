package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.ActionPopupMenu;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.ui.PopupHandler;
import com.intellij.ui.PopupMenuListenerAdapter;
import com.intellij.util.ui.tree.TreeUtil;
import org.jetbrains.annotations.NotNull;

import javax.swing.JTree;
import javax.swing.event.PopupMenuEvent;
import javax.swing.tree.TreePath;
import java.awt.Component;

/**
 * The context menu of the tree: the editor tab bar's own menu for a tab (see {@link TabPopupGroup}), so it offers the
 * same actions, and "Close Group" etc. for groups. Like in the tab bar, neither the selection nor the current tab
 * changes: the menu's data context is taken for the clicked node.
 */
final class TabContextMenu extends PopupHandler {

    private static final String GROUP_POPUP_MENU = "TabGroups.GroupPopupMenu";

    private final JTree tree;
    private final TabDataProvider dataProvider;
    private final Runnable afterMenu;

    /** @param afterMenu called when the menu closes, to refresh the tree after what its action did */
    TabContextMenu(@NotNull JTree tree, @NotNull TabDataProvider dataProvider, @NotNull Runnable afterMenu) {
        this.tree = tree;
        this.dataProvider = dataProvider;
        this.afterMenu = afterMenu;
    }

    @Override
    public void invokePopup(Component component, int x, int y) {
        // Across the full width of the row, like the hover highlight (TreeHoverListener) and the selection.
        TreePath path = TreeUtil.getPathForLocation(tree, x, y);
        if (path == null) return;
        TabTreeNode node = TreeNodes.nodeOf(path.getLastPathComponent());
        if (node == null) return;

        ActionManager actionManager = ActionManager.getInstance();
        AnAction group;
        String place;
        if (node.getEntry() != null) {
            group = TabPopupGroup.forTabBarMenu();
            place = ActionPlaces.EDITOR_TAB_POPUP;
        } else {
            group = actionManager.getAction(GROUP_POPUP_MENU);
            place = ActionPlaces.TOOLWINDOW_POPUP;
        }
        if (!(group instanceof ActionGroup actionGroup)) return;

        DataContext dataContext = dataProvider.dataContextFor(path);
        ActionPopupMenu popupMenu = actionManager.createActionPopupMenu(place, actionGroup);
        popupMenu.setTargetComponent(tree);
        popupMenu.setDataContext(() -> dataContext);
        popupMenu.getComponent().show(component, x, y);
        // Pin, split, move etc. send no event the tree listens to; refresh once the menu has done its work.
        popupMenu.getComponent().addPopupMenuListener(new PopupMenuListenerAdapter() {
            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                afterMenu.run();
            }
        });
    }
}
