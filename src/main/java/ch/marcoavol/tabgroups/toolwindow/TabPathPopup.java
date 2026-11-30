package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.ui.popup.JBPopup;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.JBColor;
import com.intellij.ui.ScreenUtil;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.ui.render.RenderingUtil;
import com.intellij.util.ui.JBInsets;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.MouseEventAdapter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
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
 * The popup over the hovered row. For a tab it shows the path of its file in front of the name (if <i>Show full
 * path on mouse hover</i> is on in the Editor Tabs settings), grayed, with the name where it is in the tree; for
 * any row it shows a name that is cut off at the right edge of the tree in full. Where the popup goes, also at the
 * edges of the screen, is decided by {@link TabPathPopupLayout}.
 * <p>
 * Like the popup that shows long rows in full in the Project view, it covers the row, so the mouse events it gets
 * are passed on to the tree: a click on the name acts on the row, a click on the action icon (× or pin) on the
 * action icon. It goes away when the mouse leaves the row, the tree changes, scrolls or is hidden.
 */
final class TabPathPopup implements Disposable {

    /** Space between the left edge of the popup and the path. */
    private static final int PADDING = 6;

    private final TabGroupsTree tree;
    private final TabGroupsCellRenderer renderer;
    private final SimpleColoredComponent text = new SimpleColoredComponent();
    private final JLabel action = new JLabel();
    private final JPanel content = new JPanel(new BorderLayout());
    /** Measures the width of the path and of the name. */
    private final SimpleColoredComponent measure = new SimpleColoredComponent();
    private @Nullable JBPopup popup;
    /** The row the popup is shown for, or -1. */
    private int row = -1;
    /** The bounds of the popup on the screen, inside its border. */
    private @Nullable Rectangle shownBounds;

    TabPathPopup(@NotNull TabGroupsTree tree, @NotNull TabGroupsCellRenderer renderer, @NotNull Disposable parent) {
        this.tree = tree;
        this.renderer = renderer;
        text.setOpaque(false);
        text.setMyBorder(null);
        measure.setIpad(JBInsets.emptyInsets());
        measure.setMyBorder(null);
        action.setBorder(JBUI.Borders.empty(0, ActionIcons.LEFT_GAP, 0, ActionIcons.RIGHT_GAP));
        content.add(text, BorderLayout.CENTER);
        content.add(action, BorderLayout.EAST);
        content.setBorder(BorderFactory.createLineBorder(JBColor.border()));
        installForwarding();
        installOnTree();
        Disposer.register(parent, this);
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
        if (newRow != row || popup == null || !popup.isVisible()) show(newRow);
    }

    /**
     * What the popup shows for a row: the directory in front of the name (empty for none) and the widths, in the
     * row as it is rendered right now.
     *
     * @param textStart where the name starts in the tree
     * @param cutOff    whether the name is cut off at either edge of the visible part of the tree
     */
    record Content(@NotNull TreePath path, @NotNull Rectangle bounds, boolean selected, @NotNull String directory,
                   int pathWidth, int nameWidth, int textStart, boolean cutOff) {
    }

    /** What the popup would show for the row, or null if there is nothing to show. Renders the row. */
    @Nullable Content contentOf(int forRow) {
        TreePath path = tree.getPathForRow(forRow);
        TabTreeNode node = path == null ? null : TreeNodes.nodeOf(path.getLastPathComponent());
        Rectangle bounds = path == null ? null : tree.getPathBounds(path);
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT || bounds == null) return null;
        boolean selected = tree.isRowSelected(forRow);
        tree.getCellRenderer().getTreeCellRendererComponent(tree, path.getLastPathComponent(), selected,
                tree.isExpanded(forRow), tree.getModel().isLeaf(path.getLastPathComponent()), forRow, tree.hasFocus());
        SimpleColoredComponent rendered = renderer.renderedText();
        String directory = directoryOf(node.getEntry());

        measure.setFont(rendered.getFont());
        measure.clear();
        copyFragments(rendered, measure);
        int nameWidth = measure.getPreferredSize().width;
        int pathWidth = directory.isEmpty() ? 0 : widthOf(directory);

        Rectangle visible = tree.getVisibleRect();
        int textStart = bounds.x + renderer.renderedTextStart();
        int textEnd = visible.x + visible.width - actionWidth();
        boolean cutOff = textStart < visible.x || textStart + nameWidth > textEnd;
        if (pathWidth == 0 && !cutOff) return null;
        return new Content(path, bounds, selected, directory, pathWidth, nameWidth, textStart, cutOff);
    }

    /** The space at the right end of a row for the action icon, with its gaps. */
    private static int actionWidth() {
        return ActionIcons.areaStart() + JBUI.scale(ActionIcons.LEFT_GAP);
    }

    /** Shows the popup for the row, if there is something to show; else hides it. */
    private void show(int newRow) {
        Content shown = isActive() ? contentOf(newRow) : null;
        if (shown == null) {
            hide();
            return;
        }
        SimpleColoredComponent rendered = renderer.renderedText();
        TreePath path = shown.path();
        Rectangle bounds = shown.bounds();
        boolean selected = shown.selected();
        String directory = shown.directory();
        Rectangle visible = tree.getVisibleRect();
        int rowEnd = visible.x + visible.width;
        int textStart = shown.textStart();

        Point origin = new Point(0, bounds.y);
        SwingUtilities.convertPointToScreen(origin, tree);
        Rectangle screen = ScreenUtil.getScreenRectangle(new Point(origin.x + textStart, origin.y));
        TabPathPopupLayout.Result layout = TabPathPopupLayout.compute(new TabPathPopupLayout.Input(screen,
                origin.x + Math.max(bounds.x, visible.x), origin.x + rowEnd, origin.x + textStart, shown.nameWidth(),
                shown.pathWidth(), JBUI.scale(PADDING), actionWidth()));

        text.clear();
        text.setFont(rendered.getFont());
        text.setForeground(rendered.getForeground());
        // The same space above and below the text as in the tree, so that it is at the same height.
        Insets renderedIpad = rendered.getIpad();
        Insets renderedInsets = rendered.getInsets();
        text.setIpad(new Insets(renderedIpad.top + renderedInsets.top, layout.pathX(),
                renderedIpad.bottom + renderedInsets.bottom, 0));
        if (layout.pathWidth() > 0) {
            text.append(fitFromTheEnd(directory, layout.pathWidth()), SimpleTextAttributes.GRAYED_ATTRIBUTES);
            text.appendTextPadding(layout.nameX());
        }
        copyFragments(rendered, text);
        action.setIcon(renderer.renderedActionIcon());
        content.setBackground(backgroundOf(path, selected));

        Rectangle popupBounds = new Rectangle(layout.x(), origin.y, layout.width(), bounds.height);
        if (popup != null && popup.isVisible() && popupBounds.equals(shownBounds)) {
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

    /** Refreshes the popup, e.g. for the hovered action icon or a new selection. */
    private void refresh() {
        if (row >= 0 && popup != null && popup.isVisible()) show(row);
    }

    void hide() {
        row = -1;
        shownBounds = null;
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

    /** The directory of a tab's file with a separator at the end, as the full path shows it; empty if not shown. */
    private static @NotNull String directoryOf(@Nullable TabEntry entry) {
        if (entry == null || !UISettings.getInstance().getShowTabsTooltips()) return "";
        if (!(entry.file() instanceof VirtualFile file) || !file.isValid()) return "";
        String fullPath = file.getPresentableUrl();
        return fullPath.endsWith(file.getName()) ? fullPath.substring(0, fullPath.length() - file.getName().length()) : "";
    }

    /** The end of the text that fits into the width, with "…" in front if the start is cut off. */
    private @NotNull String fitFromTheEnd(@NotNull String directory, int width) {
        if (widthOf(directory) <= width) return directory;
        int low = 0;
        int high = directory.length();
        // The shortest cut, i.e. the longest end of the text, that fits.
        while (low < high) {
            int middle = (low + high) / 2;
            if (widthOf("…" + directory.substring(middle)) <= width) high = middle; else low = middle + 1;
        }
        return low >= directory.length() ? "" : "…" + directory.substring(low);
    }

    private int widthOf(@NotNull String string) {
        measure.clear();
        measure.append(string, SimpleTextAttributes.GRAYED_ATTRIBUTES);
        return measure.getPreferredSize().width;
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

    /** Like the Project view: hints only while the IDE window (or the window it belongs to) has the focus. */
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

    private void redispatch(@NotNull MouseEvent e, int id) {
        int forRow = row;
        Rectangle popupBounds = shownBounds;
        TreePath path = forRow < 0 ? null : tree.getPathForRow(forRow);
        Rectangle bounds = path == null ? null : tree.getPathBounds(path);
        if (popupBounds == null || bounds == null) return;
        Point onScreen = e.getLocationOnScreen();
        Point point = new Point(onScreen);
        SwingUtilities.convertPointFromScreen(point, tree);
        Rectangle visible = tree.getVisibleRect();
        int rowEnd = visible.x + visible.width;
        int distanceFromEnd = popupBounds.x + popupBounds.width - onScreen.x;
        int actionWidth = actionWidth();
        // Over the action icon of the popup: the same place of the action icon of the row. Elsewhere: the row, but
        // neither its expand handle nor its action icon.
        int x = distanceFromEnd <= actionWidth
                ? rowEnd - distanceFromEnd
                : Math.max(Math.max(bounds.x, visible.x), Math.min(point.x, rowEnd - actionWidth - 1));
        int y = bounds.y + bounds.height / 2;
        tree.dispatchEvent(MouseEventAdapter.convert(e, tree, id, e.getWhen(), e.getModifiers() | e.getModifiersEx(), x, y));
        e.consume();
        if (forRow == row && id != MouseEvent.MOUSE_EXITED) refresh();
    }
}
