package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.ui.popup.JBPopup;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.util.Disposer;
import com.intellij.ui.JBColor;
import com.intellij.ui.ScreenUtil;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.ui.render.RenderingUtil;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.MouseEventAdapter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyBoundsAdapter;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

/**
 * Shows the whole row (icon, name and action icon) in a popup over a hovered tab whose name is cut off, like the
 * Project view does for long rows; groups show nothing. Unlike there, the popup covers the whole selection of the
 * row and does not reach further towards the edge of the tool window: it grows to the left from the action icon,
 * or, with no room on the left, to the right; see {@link TabNamePopupLayout}.
 * <p>
 * The popup covers the row, so the mouse events it gets are passed on to the tree: a click on the name acts on the
 * row, a click on the action icon (× or pin) on the action icon. It goes away when the mouse leaves the row and
 * when the tree changes, scrolls or is hidden.
 */
final class TabNamePopup implements Disposable {

    /** Space between the left edge of the popup and the icon. */
    private static final int PADDING = 6;

    private final TabGroupsTree tree;
    private final TabGroupsCellRenderer renderer;
    private final SimpleColoredComponent text = new SimpleColoredComponent();
    private final JLabel action = new JLabel();
    private final JPanel content = new JPanel(new BorderLayout());
    /** Measures the width of the name. */
    private final SimpleColoredComponent measure = new SimpleColoredComponent();
    private @Nullable JBPopup popup;
    /** The row the popup is shown for, or -1. */
    private int row = -1;
    /** The bounds of the popup on the screen, inside its border. */
    private @Nullable Rectangle shownBounds;
    /** Whether the mouse is over the action icon of the popup. */
    private boolean overAction;

    TabNamePopup(@NotNull TabGroupsTree tree, @NotNull TabGroupsCellRenderer renderer, @NotNull Disposable parent) {
        this.tree = tree;
        this.renderer = renderer;
        text.setOpaque(false);
        text.setMyBorder(null);
        measure.setIpad(new Insets(0, 0, 0, 0));
        measure.setMyBorder(null);
        // The action icon as in the row, but ending where the selection ends instead of at the edge of the tree.
        action.setBorder(new EmptyBorder(0, JBUI.scale(ActionIcons.LEFT_GAP), 0,
                JBUI.scale(ActionIcons.RIGHT_GAP) - selectionOffset()));
        content.add(text, BorderLayout.CENTER);
        content.add(action, BorderLayout.EAST);
        content.setBorder(BorderFactory.createLineBorder(JBColor.border()));
        installForwarding();
        installOnTree();
        Disposer.register(parent, this);
    }

    /**
     * A row whose name is cut off, as it is rendered right now.
     *
     * @param textStart where the name starts in the tree
     * @param nameWidth the width of the whole name
     * @param iconWidth the width of the icon in front of the name, with its gap; 0 for none
     */
    record Content(@NotNull TreePath path, @NotNull Rectangle bounds, boolean selected, int textStart, int nameWidth,
                   int iconWidth) {
    }

    /** The row if it is a tab whose name is cut off at either edge of the visible part of the tree, else null. */
    @Nullable Content contentOf(int forRow) {
        TreePath path = tree.getPathForRow(forRow);
        TabTreeNode node = path == null ? null : TreeNodes.nodeOf(path.getLastPathComponent());
        Rectangle bounds = path == null ? null : tree.getPathBounds(path);
        // Only tabs: a group keeps its expand handle free and stays cut off.
        if (node == null || node.getKind() != TabTreeNode.Kind.FILE || bounds == null) return null;
        boolean selected = tree.isRowSelected(forRow);
        Object value = path.getLastPathComponent();
        tree.getCellRenderer().getTreeCellRendererComponent(tree, value, selected, tree.isExpanded(forRow),
                tree.getModel().isLeaf(value), forRow, tree.hasFocus());
        SimpleColoredComponent rendered = renderer.renderedText();
        measure.setFont(rendered.getFont());
        measure.clear();
        copyFragments(rendered, measure);
        int nameWidth = measure.getPreferredSize().width;

        Rectangle visible = tree.getVisibleRect();
        int textStart = bounds.x + renderer.renderedTextStart();
        int textEnd = visible.x + visible.width - selectionOffset() - actionWidth();
        if (textStart >= visible.x && textStart + nameWidth <= textEnd) return null;
        Icon icon = rendered.getIcon();
        int iconWidth = icon == null ? 0 : icon.getIconWidth() + rendered.getIconTextGap();
        return new Content(path, bounds, selected, textStart, nameWidth, iconWidth);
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
        Content shown = isActive() ? contentOf(newRow) : null;
        if (shown == null) {
            hide();
            return;
        }
        Rectangle bounds = shown.bounds();
        Rectangle visible = tree.getVisibleRect();
        Point origin = new Point(0, bounds.y);
        SwingUtilities.convertPointToScreen(origin, tree);
        TabNamePopupLayout.Result layout = TabNamePopupLayout.compute(new TabNamePopupLayout.Input(
                ScreenUtil.getScreenRectangle(new Point(origin.x + shown.textStart(), origin.y)),
                origin.x + visible.x + selectionOffset(), origin.x + visible.x + visible.width - selectionOffset(),
                origin.x + shown.textStart(), shown.nameWidth(), shown.iconWidth(), JBUI.scale(PADDING), actionWidth()));

        SimpleColoredComponent rendered = renderer.renderedText();
        text.clear();
        text.setFont(rendered.getFont());
        text.setForeground(rendered.getForeground());
        text.setIcon(rendered.getIcon());
        text.setIconTextGap(rendered.getIconTextGap());
        // The same space above and below as in the tree, so that icon and text are at the same height.
        Insets ipad = rendered.getIpad();
        Insets insets = rendered.getInsets();
        text.setIpad(new Insets(ipad.top + insets.top, layout.nameX() - shown.iconWidth(), ipad.bottom + insets.bottom, 0));
        copyFragments(rendered, text);
        updateActionIcon(shown.path());
        content.setBackground(backgroundOf(shown.path(), shown.selected()));

        Rectangle popupBounds = new Rectangle(layout.x(), origin.y, layout.width(), bounds.height);
        if (isShowing() && popupBounds.equals(shownBounds)) {
            row = newRow;
            content.repaint();
            return;
        }
        hide();
        row = newRow;
        shownBounds = popupBounds;
        // The border goes around the row, so that inside it everything is where it is in the tree.
        Insets border = content.getInsets();
        content.setPreferredSize(new Dimension(popupBounds.width + border.left + border.right,
                popupBounds.height + border.top + border.bottom));
        popup = JBPopupFactory.getInstance().createComponentPopupBuilder(content, null)
                .setFocusable(false)
                .setRequestFocus(false)
                .setResizable(false)
                .setMovable(false)
                .setShowBorder(false)
                .setShowShadow(false)
                .setCancelKeyEnabled(false)
                .setCancelOnClickOutside(true)
                .setCancelOnWindowDeactivation(true)
                .setCancelOnOtherWindowOpen(true)
                .setBelongsToGlobalPopupStack(false)
                .setLocateWithinScreenBounds(false)
                .createPopup();
        popup.show(new RelativePoint(new Point(popupBounds.x - border.left, popupBounds.y - border.top)));
    }

    /** The action icon of the row as when it is hovered: the popup is only shown for the hovered row. */
    private void updateActionIcon(@NotNull TreePath path) {
        TabTreeNode node = TreeNodes.nodeOf(path.getLastPathComponent());
        if (node == null) return;
        TabEntry entry = node.getEntry();
        action.setIcon(entry != null
                ? ActionIcons.forTab(entry, true, overAction)
                : ActionIcons.forGroup(node, ActionIcons.hasClosableTabs(node), true, overAction));
    }

    /** Shows the popup again for the same row, e.g. for a new selection. */
    private void refresh() {
        if (row >= 0 && isShowing()) show(row);
    }

    private boolean isShowing() {
        return popup != null && popup.isVisible();
    }

    void hide() {
        row = -1;
        shownBounds = null;
        overAction = false;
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

    /** How far the IDE's tree draws the selection from the left and right edge of its visible part. */
    private static int selectionOffset() {
        return JBUI.scale(DefaultTreeUI.HORIZONTAL_SELECTION_OFFSET);
    }

    /** The space between the end of the name and the end of the selection, for the action icon. */
    private static int actionWidth() {
        return ActionIcons.areaStart() + JBUI.scale(ActionIcons.LEFT_GAP) - selectionOffset();
    }

    private static void copyFragments(@NotNull SimpleColoredComponent from, @NotNull SimpleColoredComponent to) {
        SimpleColoredComponent.ColoredIterator fragments = from.iterator();
        while (fragments.hasNext()) {
            fragments.next();
            to.append(fragments.getFragment(), fragments.getTextAttributes());
        }
    }

    /** The background the tree paints for the row: selected, hovered or with the colour of its file. */
    private @NotNull Color backgroundOf(@NotNull TreePath path, boolean selected) {
        if (selected) return RenderingUtil.getBackground(tree, true);
        Color hover = RenderingUtil.getHoverBackground(tree);
        if (hover != null) return hover;
        Color fileColor = tree.getFileColorFor(path.getLastPathComponent());
        return fileColor != null ? fileColor : RenderingUtil.getBackground(tree);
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
                if (content.getMousePosition() == null) hide();
            }
        };
        tree.addMouseListener(mouse);
        tree.addMouseMotionListener(mouse);
        // Scrolling moves the tree inside its viewport.
        tree.addComponentListener(new ComponentAdapter() {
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
        });
        tree.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & (HierarchyEvent.SHOWING_CHANGED | HierarchyEvent.PARENT_CHANGED)) != 0) hide();
        });
        tree.addHierarchyBoundsListener(new HierarchyBoundsAdapter() {
            @Override
            public void ancestorMoved(HierarchyEvent e) {
                hide();
            }

            @Override
            public void ancestorResized(HierarchyEvent e) {
                hide();
            }
        });
        tree.addTreeExpansionListener(new TreeExpansionListener() {
            @Override
            public void treeExpanded(TreeExpansionEvent event) {
                hide();
            }

            @Override
            public void treeCollapsed(TreeExpansionEvent event) {
                hide();
            }
        });
        tree.getModel().addTreeModelListener(new TreeModelListener() {
            @Override
            public void treeNodesChanged(TreeModelEvent e) {
                hide();
            }

            @Override
            public void treeNodesInserted(TreeModelEvent e) {
                hide();
            }

            @Override
            public void treeNodesRemoved(TreeModelEvent e) {
                hide();
            }

            @Override
            public void treeStructureChanged(TreeModelEvent e) {
                hide();
            }
        });
        tree.addTreeSelectionListener(e -> SwingUtilities.invokeLater(this::refresh));
    }

    /** Passes the mouse events of the popup on to the tree, at the matching place of the row. */
    private void installForwarding() {
        MouseAdapter forward = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                redispatch(e, MouseEvent.MOUSE_MOVED);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                // Not when the mouse moved back onto the tree, which then decides itself, nor when the popup was
                // replaced by the one for another row under the mouse.
                if (tree.getMousePosition() == null && content.getMousePosition() == null) {
                    hide();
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
        };
        for (Component component : new Component[]{content, text, action}) {
            component.addMouseListener(forward);
            component.addMouseMotionListener(forward);
            component.addMouseWheelListener(forward);
        }
    }

    /**
     * Passes a mouse event of the popup on to the tree. Over the action icon of the popup it goes to the same place
     * of the action icon of the row; elsewhere to the row, but neither to its expand handle nor its action icon.
     */
    private void redispatch(@NotNull MouseEvent e, int id) {
        Rectangle popupBounds = shownBounds;
        TreePath path = row < 0 ? null : tree.getPathForRow(row);
        Rectangle bounds = path == null ? null : tree.getPathBounds(path);
        if (popupBounds == null || bounds == null) return;
        Point onScreen = e.getLocationOnScreen();
        Point point = new Point(onScreen);
        SwingUtilities.convertPointFromScreen(point, tree);
        Rectangle visible = tree.getVisibleRect();
        int selectionEnd = visible.x + visible.width - selectionOffset();
        int distanceFromEnd = popupBounds.x + popupBounds.width - onScreen.x;
        int x = distanceFromEnd <= actionWidth()
                ? selectionEnd - distanceFromEnd
                : Math.max(Math.max(bounds.x, visible.x), Math.min(point.x, selectionEnd - actionWidth() - 1));
        int y = bounds.y + bounds.height / 2;
        tree.dispatchEvent(MouseEventAdapter.convert(e, tree, id, e.getWhen(), e.getModifiersEx(), x, y));
        e.consume();
        // The hit area of the action icon, as in ActionIconHandler.isOverActionIcon, from the end of the selection.
        boolean overActionNow = distanceFromEnd > ActionIcons.areaEnd() - selectionOffset()
                && distanceFromEnd <= ActionIcons.areaStart() - selectionOffset();
        if (overActionNow != overAction && id != MouseEvent.MOUSE_EXITED && isShowing()) {
            overAction = overActionNow;
            updateActionIcon(path);
        }
    }
}
