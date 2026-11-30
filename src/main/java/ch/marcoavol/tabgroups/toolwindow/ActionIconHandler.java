package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.project.Project;
import com.intellij.ui.hover.TreeHoverListener;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.util.ui.tree.TreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.TreePath;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.entryOf;
import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.nodeOf;

/**
 * The mouse on the rows of the tree: whether it is over the action icon (× or pin, see {@link ActionIcons}), what a
 * click on the icon does, and single and middle clicks on tabs. Double clicks are handled by
 * {@code EditSourceOnDoubleClickHandler}.
 */
final class ActionIconHandler {

    private final Project project;
    private final TabCommands commands;
    /** Whether the mouse is over the action icon of the hovered row (see {@link TreeHoverListener#getHoveredRow}). */
    private boolean hoverOverAction;

    ActionIconHandler(@NotNull Project project, @NotNull TabCommands commands) {
        this.project = project;
        this.commands = commands;
    }

    /** Listens to clicks and to the mouse moving over the tree. */
    void installOn(@NotNull JTree tree) {
        MouseHandler mouseHandler = new MouseHandler(tree);
        tree.addMouseListener(mouseHandler);
        tree.addMouseMotionListener(mouseHandler);
    }

    /** Whether the mouse is over the action icon of the hovered row, for the renderer. */
    boolean isOverAction() {
        return hoverOverAction;
    }

    /** The path of the row under the mouse if the mouse is over that row's visible action icon, else null. */
    @Nullable TreePath pathAt(@NotNull JTree tree, @NotNull MouseEvent e) {
        // The row at the mouse's height, regardless of the horizontal position.
        TreePath path = TreeUtil.getPathForLocation(tree, e.getX(), e.getY());
        if (path == null || !isOverActionIcon(tree, path, e.getX())) return null;
        TabTreeNode node = nodeOf(path.getLastPathComponent());
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT) return null;
        TabEntry entry = node.getEntry();
        boolean closeButton = ActionIcons.showsCloseButton();
        if (entry != null) return entry.pinned() || closeButton ? path : null;
        return node.isPinned() || closeButton && ActionIcons.hasClosableTabs(node) ? path : null;
    }

    /** Runs the action icon of a row: unpins a pinned tab or group, closes any other tab or the closable tabs of a group. */
    void run(@NotNull TreePath path) {
        TabTreeNode node = nodeOf(path.getLastPathComponent());
        if (node == null) return;
        TabEntry entry = node.getEntry();
        if (entry != null) {
            if (entry.pinned()) commands.unpin(entry); else commands.close(entry);
        } else if (node.isPinned() && node.getPinKey() != null) {
            TabGroupingSettings.getInstance(project).setGroupPinned(node.getPinKey(), false);
        } else {
            commands.closeGroup(node);
        }
    }

    /**
     * Whether x is over the action icon (× or pin) of the row. The icon sits at the right end of the renderer.
     * The IDE's tree UI ({@link DefaultTreeUI}) stretches renderers to the right edge of the visible part of the tree
     * and, as the tree asks it to (see {@link TabGroupsTree}), also shrinks longer ones to it, so the icon is at the
     * right edge of the tool window, wherever the tree is scrolled to; other tree UIs paint the renderer at its
     * preferred width.
     */
    static boolean isOverActionIcon(@NotNull JTree tree, @NotNull TreePath path, int x) {
        Rectangle bounds = tree.getPathBounds(path);
        if (bounds == null) return false;
        int right = bounds.x + bounds.width;
        if (tree.getUI() instanceof DefaultTreeUI) {
            Rectangle visible = tree.getVisibleRect();
            right = visible.x + visible.width;
        }
        return x >= right - ActionIcons.areaStart() && x < right - ActionIcons.areaEnd();
    }

    private void setHoverOverAction(@NotNull JTree tree, boolean overAction) {
        if (overAction == hoverOverAction) return;
        hoverOverAction = overAction;
        tree.repaint();
    }

    private final class MouseHandler extends MouseAdapter {
        private final JTree tree;

        MouseHandler(@NotNull JTree tree) {
            this.tree = tree;
        }

        @Override
        public void mouseClicked(MouseEvent e) {
            TreePath path = TreeUtil.getPathForLocation(tree, e.getX(), e.getY());
            if (path == null) return;
            TabEntry entry = entryOf(path.getLastPathComponent());
            if (entry == null) return;

            if (SwingUtilities.isMiddleMouseButton(e)) {
                e.consume();
                commands.close(entry);
            } else if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) {
                commands.show(entry); // double click: see EditSourceOnDoubleClickHandler
            }
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            // The hovered row itself is tracked by TreeHoverListener across the full width of the tree, so the ×
            // stays visible while moving to it; only whether the mouse is over the × is tracked here.
            TreePath path = TreeUtil.getPathForLocation(tree, e.getX(), e.getY());
            setHoverOverAction(tree, path != null && isOverActionIcon(tree, path, e.getX()));
        }

        @Override
        public void mouseExited(MouseEvent e) {
            setHoverOverAction(tree, false);
        }
    }
}
