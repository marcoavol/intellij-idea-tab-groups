package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.util.ui.MouseEventAdapter;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

import static ch.marcoavol.tabgroups.toolwindow.TabGroupsTree.selectionOffset;

/**
 * Passes the mouse events of the popup of {@link TabNamePopup} on to the tree, at the matching place of the row, so
 * that a click on the name acts on the row and a click on the action icon (× or pin) on the action icon.
 */
final class TabNamePopupMouse extends MouseAdapter {

    private final TabNamePopup popup;
    private final TabGroupsTree tree;
    private final TabNamePopupContent content;

    private TabNamePopupMouse(@NotNull TabNamePopup popup, @NotNull TabGroupsTree tree,
                              @NotNull TabNamePopupContent content) {
        this.popup = popup;
        this.tree = tree;
        this.content = content;
    }

    static void install(@NotNull TabNamePopup popup, @NotNull TabGroupsTree tree, @NotNull TabNamePopupContent content) {
        TabNamePopupMouse forward = new TabNamePopupMouse(popup, tree, content);
        for (JComponent component : content.mouseTargets()) {
            component.addMouseListener(forward);
            component.addMouseMotionListener(forward);
            component.addMouseWheelListener(forward);
        }
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        redispatch(e, MouseEvent.MOUSE_MOVED);
    }

    @Override
    public void mouseExited(MouseEvent e) {
        // Not when the mouse moved back onto the tree, which then decides itself, nor when the popup was replaced by
        // the one for another row under the mouse.
        if (tree.getMousePosition() == null && content.component().getMousePosition() == null) {
            popup.hide();
            redispatch(e, MouseEvent.MOUSE_EXITED);
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        redispatch(e, e.getID());
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        redispatch(e, e.getID());
    }

    @Override
    public void mousePressed(MouseEvent e) {
        redispatch(e, e.getID());
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        redispatch(e, e.getID());
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        redispatch(e, e.getID());
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        redispatch(e, e.getID());
    }

    /**
     * Over the action icon of the popup the event goes to the same place of the action icon of the row; elsewhere to
     * the row, but neither to its expand handle nor its action icon.
     */
    private void redispatch(@NotNull MouseEvent e, int id) {
        Rectangle popupBounds = popup.shownBounds();
        Rectangle row = popup.shownRowBounds();
        if (popupBounds == null || row == null) return;
        Point onScreen = e.getLocationOnScreen();
        Point point = new Point(onScreen);
        SwingUtilities.convertPointFromScreen(point, tree);
        int selectionEnd = tree.selectionEnd();
        int actionWidth = TabNamePopupContent.actionWidth();
        int distanceFromEnd = popupBounds.x + popupBounds.width - onScreen.x;
        int x = distanceFromEnd <= actionWidth
                ? selectionEnd - distanceFromEnd
                : Math.max(Math.max(row.x, tree.getVisibleRect().x), Math.min(point.x, selectionEnd - actionWidth - 1));
        int y = row.y + row.height / 2;
        tree.dispatchEvent(MouseEventAdapter.convert(e, tree, id, e.getWhen(), e.getModifiersEx(), x, y));
        e.consume();
        // The hit area of the action icon, as in ActionIconHandler.isOverActionIcon, from the end of the selection.
        if (id != MouseEvent.MOUSE_EXITED && popup.isShowing()) {
            content.setOverAction(distanceFromEnd > ActionIcons.areaEnd() - selectionOffset()
                    && distanceFromEnd <= ActionIcons.areaStart() - selectionOffset());
        }
    }
}
