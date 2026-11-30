package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ui.render.RenderingHelper;
import com.intellij.ui.treeStructure.Tree;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.DefaultTreeSelectionModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;

/**
 * The tree of the tool window. It differs from a plain tree in how it takes mouse presses, like the tab bar: a click
 * on the action icon (× or pin) only runs the icon, and right or middle clicks do not select the row. Rows get the
 * background colours of the editor tabs.
 * <p>
 * Names are not shortened. Like the Project view, the tree scrolls horizontally if a row is wider than its visible
 * part. Unlike there, each row ends at the right edge of the visible part, wherever the tree is scrolled to, so the
 * action icon stays there; a longer name is cut off under it and its tooltip shows the full name.
 */
final class TabGroupsTree extends Tree {

    private final ActionIconHandler actionIcons;
    private final FileColors fileColors;
    /** Set while a right or middle mouse press is processed, so that it does not change the selection. */
    private boolean keepSelection;

    TabGroupsTree(@NotNull DefaultTreeModel model, @NotNull ActionIconHandler actionIcons, @NotNull FileColors fileColors) {
        super(model);
        this.actionIcons = actionIcons;
        this.fileColors = fileColors;
        setRootVisible(false);
        setShowsRootHandles(true);
        // As in the Run tool window's test tree: rows end at the right edge of the visible part, also while the tree
        // scrolls horizontally. The popup with the whole row is off, as it would show the action icon at its end.
        putClientProperty(RenderingHelper.SHRINK_LONG_RENDERER, true);
        putClientProperty(RenderingHelper.SHRINK_LONG_SELECTION, true);
        setExpandableItemsEnabled(false);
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
     * The renderer's tooltip, else the full name of a row that is cut off at the right edge of the visible part.
     */
    @Override
    public @Nullable String getToolTipText(MouseEvent e) {
        String toolTip = super.getToolTipText(e);
        if (toolTip != null || e == null) return toolTip;
        TreePath path = getPathForLocation(e.getX(), e.getY());
        if (path == null) return null;
        TabTreeNode node = TreeNodes.nodeOf(path.getLastPathComponent());
        Rectangle bounds = getPathBounds(path);
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT || bounds == null) return null;
        Rectangle visible = getVisibleRect();
        if (bounds.x + bounds.width <= visible.x + visible.width) return null;
        return node.getEntry() != null ? node.getEntry().name() : node.getLabel();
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
}
