package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.ui.popup.JBPopup;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.ui.popup.PopupCornerType;
import com.intellij.openapi.util.Disposer;
import com.intellij.ui.ScreenUtil;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.tree.TreeModelAdapter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.SwingUtilities;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.TreePath;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyBoundsListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Shows the whole row (icon, name and action icon) in a popup over a hovered tab whose name is cut off, like the
 * Project view does for long rows; groups show nothing. Unlike there, the popup covers the whole selection of the
 * row and grows to the left from the action icon, which stays where it is.
 * <p>
 * This class decides when the popup is shown and where ({@link TabNamePopupLayout}); {@link TabNamePopupContent} is
 * what it shows and {@link TabNamePopupMouse} passes its mouse events on to the tree. It goes away when the mouse
 * leaves the row and when the tree changes, scrolls or is hidden.
 */
final class TabNamePopup implements Disposable {

    /** Space between the left edge of the popup and the icon. */
    private static final int PADDING = 6;

    private final TabGroupsTree tree;
    private final TabNamePopupContent content;
    private @Nullable JBPopup popup;
    /** The row the popup is shown for, or -1. */
    private int row = -1;
    /** The bounds of the popup on the screen, or null. */
    private @Nullable Rectangle shownBounds;

    TabNamePopup(@NotNull TabGroupsTree tree, @NotNull TabGroupsCellRenderer renderer, @NotNull Disposable parent) {
        this.tree = tree;
        this.content = new TabNamePopupContent(tree, renderer);
        TabNamePopupMouse.install(this, tree, content);
        installOnTree();
        Disposer.register(parent, this);
    }

    /** The bounds of the popup on the screen, or null if it is not shown. */
    @Nullable Rectangle shownBounds() {
        return shownBounds;
    }

    /** The bounds in the tree of the row the popup is shown for, or null. */
    @Nullable Rectangle shownRowBounds() {
        TreePath path = row < 0 ? null : tree.getPathForRow(row);
        return path == null ? null : tree.getPathBounds(path);
    }

    boolean isShowing() {
        return popup != null && popup.isVisible();
    }

    void hide() {
        row = -1;
        shownBounds = null;
        content.setOverAction(false);
        if (popup != null) {
            JBPopup shown = popup;
            popup = null;
            shown.cancel();
        }
    }

    @Override
    public void dispose() {
        hide();
    }

    /** Shows the popup for the row under the mouse, or hides it. */
    private void update(@NotNull Point point) {
        TreePath path = tree.getClosestPathForLocation(point.x, point.y);
        Rectangle bounds = path == null ? null : tree.getPathBounds(path);
        if (bounds == null || point.y < bounds.y || point.y >= bounds.y + bounds.height) {
            hide();
            return;
        }
        int newRow = tree.getRowForPath(path);
        if (newRow != row || !isShowing()) show(newRow);
    }

    /** Shows the popup for the row if its name is cut off, else hides it. */
    private void show(int newRow) {
        TabNamePopupContent.CutOffTab tab = isActive() ? content.cutOffTab(newRow) : null;
        if (tab == null) {
            hide();
            return;
        }
        Point origin = new Point(0, tab.bounds().y);
        SwingUtilities.convertPointToScreen(origin, tree);
        int selectionEnd = origin.x + tree.selectionEnd();
        TabNamePopupLayout.Result layout = TabNamePopupLayout.compute(new TabNamePopupLayout.Input(
                ScreenUtil.getScreenRectangle(new Point(selectionEnd - 1, origin.y)),
                origin.x + tree.selectionStart(), selectionEnd, tab.nameWidth(), tab.iconWidth(),
                JBUI.scale(PADDING), TabNamePopupContent.actionWidth()));
        content.show(tab, layout.nameX());

        Rectangle bounds = new Rectangle(layout.x(), origin.y, layout.width(), tab.bounds().height);
        if (!isShowing() || !bounds.equals(shownBounds)) {
            hide();
            open(bounds);
        }
        row = newRow;
    }

    /** Opens the popup at the bounds on the screen. */
    private void open(@NotNull Rectangle bounds) {
        shownBounds = bounds;
        content.component().setPreferredSize(bounds.getSize());
        popup = JBPopupFactory.getInstance().createComponentPopupBuilder(content.component(), null)
                .setFocusable(false)
                .setRequestFocus(false)
                .setResizable(false)
                .setMovable(false)
                .setShowBorder(false)
                .setShowShadow(false)
                // The system rounds the corners of the popup; like a tooltip, they match the tree's selection.
                .addUserData(PopupCornerType.RoundedTooltip)
                .setCancelKeyEnabled(false)
                .setCancelOnClickOutside(true)
                .setCancelOnWindowDeactivation(true)
                .setCancelOnOtherWindowOpen(true)
                .setBelongsToGlobalPopupStack(false)
                .setLocateWithinScreenBounds(false)
                .createPopup();
        popup.show(new RelativePoint(bounds.getLocation()));
    }

    /** Like the Project view: only while the IDE window (or the window it belongs to) has the focus. */
    private boolean isActive() {
        if (!tree.isShowing()) return false;
        for (Window window = SwingUtilities.getWindowAncestor(tree); window != null; window = window.getOwner()) {
            if (window.isFocused()) return true;
        }
        return false;
    }

    private void installOnTree() {
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                update(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                // Not when the mouse moved onto the popup, which shows up under it.
                if (content.component().getMousePosition() == null) hide();
            }
        };
        tree.addMouseListener(mouse);
        tree.addMouseMotionListener(mouse);
        HideOnChange hideOnChange = new HideOnChange();
        tree.addComponentListener(hideOnChange);
        tree.addHierarchyBoundsListener(hideOnChange);
        tree.addTreeExpansionListener(hideOnChange);
        tree.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & (HierarchyEvent.SHOWING_CHANGED | HierarchyEvent.PARENT_CHANGED)) != 0) hide();
        });
        tree.getModel().addTreeModelListener(TreeModelAdapter.create((event, type) -> hide()));
        // A new selection changes the background: show the popup again for the same row.
        tree.addTreeSelectionListener(e -> SwingUtilities.invokeLater(() -> {
            if (row >= 0 && isShowing()) show(row);
        }));
    }

    /**
     * Hides the popup when the row may have moved: the tree scrolls (it moves inside its viewport), is resized,
     * hidden or moved with its window, or its rows expand or collapse.
     */
    private final class HideOnChange extends ComponentAdapter implements HierarchyBoundsListener, TreeExpansionListener {

        @Override
        public void componentMoved(ComponentEvent e) {
            hide();
        }

        @Override
        public void componentResized(ComponentEvent e) {
            hide();
        }

        @Override
        public void componentHidden(ComponentEvent e) {
            hide();
        }

        @Override
        public void ancestorMoved(HierarchyEvent e) {
            hide();
        }

        @Override
        public void ancestorResized(HierarchyEvent e) {
            hide();
        }

        @Override
        public void treeExpanded(TreeExpansionEvent event) {
            hide();
        }

        @Override
        public void treeCollapsed(TreeExpansionEvent event) {
            hide();
        }
    }
}
