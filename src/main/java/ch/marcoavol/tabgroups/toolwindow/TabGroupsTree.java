package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.IconLoader;
import com.intellij.openapi.util.registry.Registry;
import com.intellij.ui.ColorUtil;
import com.intellij.ui.JBColor;
import com.intellij.ui.render.RenderingHelper;
import com.intellij.ui.render.RenderingUtil;
import com.intellij.ui.tree.ui.Control;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.ui.treeStructure.Tree;
import com.intellij.util.ui.ImageUtil;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.DefaultTreeSelectionModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.Objects;

import static com.intellij.ui.paint.RectanglePainter.FILL;

/**
 * The tree of the tool window. It differs from a plain tree in how it takes mouse presses, like the tab bar: a click
 * on the action icon (× or pin) only runs the icon, and right or middle clicks do not select the row. Rows get the
 * background colours of the editor tabs, inset like the selection. The expand arrow sits as far inside the row as
 * the action icon, with any theme (see {@link AlignedArrowPainter}). The current tab stays marked like an unfocused
 * selection while another row is selected, e.g. a group. With several editor windows, the tab that each of the others
 * shows is marked more faintly, and a thin line separates the windows.
 * <p>
 * Names are not shortened. Like the Project view, the tree scrolls horizontally if a row is wider than its visible
 * part. Unlike there, each row ends at the right edge of the visible part, wherever the tree is scrolled to, so the
 * action icon stays there; a longer name is cut off under it and shown in full on hover
 * (see {@link TabNamePopup}).
 */
final class TabGroupsTree extends Tree {

    /** How strongly the tab shown by another editor window is marked, compared with the current tab. */
    private static final double SHOWN_TAB_ALPHA = 0.5;
    /** Shown in a dragged row where it can be dropped. */
    private static final Icon DROP = IconLoader.getIcon("/icons/drop.svg", TabGroupsTree.class);
    /** Shown in a dragged row where it cannot be dropped. */
    private static final Icon NO_DROP = IconLoader.getIcon("/icons/noDrop.svg", TabGroupsTree.class);
    /** How far right of and below the mouse a dragged row is drawn, so that it leaves the line of the target free. */
    private static final int DRAGGED_ROW_OFFSET = 8;
    /**
     * How opaque the background of a dragged row is, as {@link com.intellij.ide.dnd.aware.DnDAwareTree#getDragImage}
     * paints it.
     */
    private static final double DRAGGED_ROW_ALPHA = 0.7;

    private final Project project;
    private final ActionIconHandler actionIcons;
    private final FileColors fileColors;
    /** Set while a right or middle mouse press is processed, so that it does not change the selection. */
    private boolean keepSelection;
    private @Nullable DraggedRow draggedRow;

    /**
     * A row that is dragged (see {@link TabDragAndDrop}).
     *
     * @param image     the row as the tree shows it
     * @param mouse     where the mouse is
     * @param droppable whether the row can be dropped there
     */
    record DraggedRow(@NotNull Image image, @NotNull Point mouse, boolean droppable) {
    }

    TabGroupsTree(@NotNull Project project, @NotNull DefaultTreeModel model, @NotNull ActionIconHandler actionIcons,
                  @NotNull FileColors fileColors) {
        super(model);
        this.project = project;
        this.actionIcons = actionIcons;
        this.fileColors = fileColors;
        setRootVisible(false);
        setShowsRootHandles(true);
        // As in the Run tool window's test tree: rows end at the right edge of the visible part, also while the tree
        // scrolls horizontally. The platform's popup with the whole row is off, as it always grows to the right, also
        // over the edge of the screen; TabNamePopup shows the whole row instead.
        putClientProperty(RenderingHelper.SHRINK_LONG_RENDERER, true);
        putClientProperty(RenderingHelper.SHRINK_LONG_SELECTION, true);
        setExpandableItemsEnabled(false);
        putClientProperty(Control.Painter.KEY, new AlignedArrowPainter(this));
        setSelectionModel(new DefaultTreeSelectionModel() {
            @Override
            public void setSelectionPaths(TreePath[] paths) {
                if (!keepSelection) super.setSelectionPaths(paths);
            }

            @Override
            public void addSelectionPaths(TreePath[] paths) {
                if (!keepSelection) super.addSelectionPaths(paths);
            }
        });
        getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
    }

    /**
     * Clicks on the action icon (× or pin) are handled here and not passed on, so the tree neither selects
     * nor expands/collapses the row. The action runs on release, which also works if the mouse moved a bit.
     */
    @Override
    protected void processMouseEvent(MouseEvent e) {
        TreePath actionPath = SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger() ? actionIcons.pathAt(this, e) : null;
        if (actionPath != null) {
            if (e.getID() == MouseEvent.MOUSE_RELEASED) actionIcons.run(actionPath);
            if (e.getID() == MouseEvent.MOUSE_PRESSED || e.getID() == MouseEvent.MOUSE_RELEASED
                    || e.getID() == MouseEvent.MOUSE_CLICKED) {
                e.consume();
                return;
            }
        }
        // Like in the tab bar, a right or middle click must not select the row: the context menu acts on the
        // clicked node (see TabContextMenu) and a middle click closes it.
        if (e.getID() == MouseEvent.MOUSE_PRESSED && !SwingUtilities.isLeftMouseButton(e)) {
            keepSelection = true;
            try {
                super.processMouseEvent(e);
            } finally {
                keepSelection = false;
            }
            return;
        }
        super.processMouseEvent(e);
    }

    /**
     * Rows get the background colours of the editor tabs (see {@link FileColors}). Like the Project view's
     * tree, the tree is transparent so that the colours show. Whether a file has a colour is decided by the
     * colour providers, as for the tab bar.
     */
    @Override
    public boolean isFileColorsEnabled() {
        if (isOpaque()) setOpaque(false);
        return true;
    }

    @Override
    public @Nullable Color getFileColorFor(Object object) {
        return object instanceof TabTreeNode node ? fileColors.backgroundOf(node) : null;
    }

    /** The file colours are painted by {@link #paintFileColorGutter}, not over the whole width of the row. */
    @Override
    public @Nullable Color getPathBackground(@NotNull TreePath path, int row) {
        return null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        paintWindowSeparators(g);
        paintDraggedRow(g);
    }

    /**
     * Draws the dragged row next to the mouse, with an icon for whether it can be dropped there. No row is hovered
     * meanwhile: the hover would flicker on the rows that the mouse passes.
     *
     * @param row the dragged row, or {@code null} when the drag ends or leaves the tree
     */
    void setDraggedRow(@Nullable DraggedRow row) {
        if (Objects.equals(row, draggedRow)) return;
        draggedRow = row;
        putClientProperty(RenderingUtil.PAINT_HOVERED_BACKGROUND, row != null ? false : null);
        repaint();
    }

    private void paintDraggedRow(Graphics g) {
        if (draggedRow == null) return;
        Image image = draggedRow.image();
        int x = draggedRow.mouse().x + JBUI.scale(DRAGGED_ROW_OFFSET);
        int y = draggedRow.mouse().y + JBUI.scale(DRAGGED_ROW_OFFSET);
        int height = ImageUtil.getUserHeight(image);
        Icon icon = draggedRow.droppable() ? DROP : NO_DROP;
        // The icon comes before the row, as far from the left end as the action icon of a row is from the end of the
        // selection. The action icon (× or pin) is left out, with its gaps; the row ends that far after its name.
        int gap = ActionIcons.areaEnd() - selectionOffset();
        int imageX = x + gap + icon.getIconWidth() + gap;
        int nameEnd = ImageUtil.getUserWidth(image) - ActionIcons.areaStart() - JBUI.scale(ActionIcons.LEFT_GAP);
        int width = imageX - x + nameEnd + gap;
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // Rounded like the selection.
            int arc = JBUI.CurrentTheme.Tree.ARC.get();
            g2.clip(new RoundRectangle2D.Float(x, y, width, height, arc, arc));
            g2.setColor(ColorUtil.withAlpha(RenderingUtil.getBackground(this), DRAGGED_ROW_ALPHA));
            g2.fillRect(x, y, imageX - x, height);
            UIUtil.drawImage(g2, image, imageX, y, null);
            icon.paintIcon(this, g2, x + gap, y + (height - icon.getIconHeight()) / 2);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Draws a thin line above each editor window but the first, over the rows so that the selection does not hide it,
     * on the border between two rows.
     */
    private void paintWindowSeparators(Graphics g) {
        Rectangle visible = getVisibleRect();
        int left = selectionStart();
        int width = selectionEnd() - left;
        g.setColor(JBColor.border());
        int first = getClosestRowForLocation(visible.x, visible.y);
        int last = getClosestRowForLocation(visible.x, visible.y + visible.height);
        for (int row = Math.max(first, 1); row <= last; row++) {
            TreePath path = getPathForRow(row);
            TabTreeNode node = path != null ? TreeNodes.nodeOf(path.getLastPathComponent()) : null;
            Rectangle bounds = getRowBounds(row);
            if (node == null || node.getKind() != TabTreeNode.Kind.WINDOW || bounds == null) continue;
            g.fillRect(left, bounds.y, width, JBUI.scale(1));
        }
    }

    /** Paints the row backgrounds below the rows: the file colours, then the marks of the shown tabs. */
    @Override
    protected void paintFileColorGutter(Graphics g) {
        // With the file colours at the left (registry key ide.file.colors.at.left), as the platform paints them.
        if (Registry.is("ide.file.colors.at.left")) {
            super.paintFileColorGutter(g);
        } else {
            paintFileColors(g);
        }
        paintShownTabs(g);
    }

    /**
     * Paints the file colours with the same space to the left and right edge as the selection, and rounded like it.
     * Rows next to each other with the same colour are one area, as selected rows are.
     */
    private void paintFileColors(Graphics g) {
        Rectangle visible = getVisibleRect();
        int left = selectionStart();
        int width = selectionEnd() - left;
        int arc = JBUI.CurrentTheme.Tree.ARC.get();
        int first = getClosestRowForLocation(visible.x, visible.y);
        int last = getClosestRowForLocation(visible.x, visible.y + visible.height);
        for (int row = first; row >= 0 && row <= last; row++) {
            Color color = getFileColorForRow(row);
            Rectangle bounds = getRowBounds(row);
            if (color == null || bounds == null) continue;
            g.setColor(color);
            FILL.paint((Graphics2D) g, left, bounds.y, width, bounds.height, arc);
            if (row > 0 && color.equals(getFileColorForRow(row - 1))) {
                g.fillRect(left, bounds.y, width, arc);
            }
            if (row + 1 < getRowCount() && color.equals(getFileColorForRow(row + 1))) {
                g.fillRect(left, bounds.y + bounds.height - arc, width, arc);
            }
        }
    }

    /**
     * Marks the tab that each editor window shows, as each tab bar marks its own, so that the tree shows what is on the
     * screen. Selected rows keep the selection.
     */
    private void paintShownTabs(Graphics g) {
        Rectangle visible = getVisibleRect();
        int left = selectionStart();
        int width = selectionEnd() - left;
        int arc = JBUI.CurrentTheme.Tree.ARC.get();
        int first = getClosestRowForLocation(visible.x, visible.y);
        int last = getClosestRowForLocation(visible.x, visible.y + visible.height);
        for (int row = first; row >= 0 && row <= last; row++) {
            TreePath path = getPathForRow(row);
            TabTreeNode node = path != null ? TreeNodes.nodeOf(path.getLastPathComponent()) : null;
            TabEntry entry = node != null ? node.getEntry() : null;
            Rectangle bounds = getRowBounds(row);
            Color mark = entry != null && !isRowSelected(row) ? shownTabMark(entry) : null;
            if (mark == null || bounds == null) continue;
            g.setColor(mark);
            FILL.paint((Graphics2D) g, left, bounds.y, width, bounds.height, arc);
        }
    }

    /**
     * The mark of a tab that is shown: the current tab looks like an unfocused selection, as in the Project view when
     * the focus is elsewhere. With several editor windows, the tabs that the others show are marked more faintly.
     */
    @Nullable Color shownTabMark(@NotNull TabEntry entry) {
        Color unfocusedSelection = JBUI.CurrentTheme.Tree.Selection.background(false);
        if (OpenTabs.isCurrent(project, entry)) return unfocusedSelection;
        if (entry.windowLabel() != null && OpenTabs.isShown(entry)) {
            return ColorUtil.withAlpha(unfocusedSelection, SHOWN_TAB_ALPHA);
        }
        return null;
    }

    /** Where the selection of a row starts: a bit right of the left edge of the visible part. */
    int selectionStart() {
        return getVisibleRect().x + selectionOffset();
    }

    /** Where the selection of a row ends: a bit left of the right edge of the visible part. */
    int selectionEnd() {
        Rectangle visible = getVisibleRect();
        return visible.x + visible.width - selectionOffset();
    }

    /** How far the IDE's tree draws the selection from the left and right edge of its visible part. */
    static int selectionOffset() {
        return JBUI.scale(DefaultTreeUI.HORIZONTAL_SELECTION_OFFSET);
    }
}
