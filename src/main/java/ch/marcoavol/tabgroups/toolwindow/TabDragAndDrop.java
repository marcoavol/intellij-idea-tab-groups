package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.EditorTabOption;
import ch.marcoavol.tabgroups.settings.OrderSettings;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.dnd.DnDDragStartBean;
import com.intellij.ide.dnd.DnDEvent;
import com.intellij.ide.dnd.DnDImage;
import com.intellij.ide.dnd.DnDSupport;
import com.intellij.ide.dnd.aware.DnDAwareTree;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.options.advanced.AdvancedSettings;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.ui.awt.RelativeRectangle;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.tree.TreePath;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Drag and drop in the tree, like in the tab bar ({@link TabDrop} decides what a drop does): a tab is dragged to
 * another place in its group, or without grouping in its editor window, and a group to another place among its
 * sibling groups; a line shows where it will land. A tab or group dropped on any row of another editor window moves
 * there, and a frame marks the rows of that window. The dragged row follows the mouse, as a tab does in the tab bar;
 * for a row that cannot be dropped anywhere, a hint next to the mouse says why. The order of the tabs and the windows
 * are the IDE's own (see {@link OpenTabs#sort} and {@link OpenTabs#moveTo}), so the tab bar follows; the order of the
 * groups is the plugin's (see {@link CustomGroupOrder}).
 */
final class TabDragAndDrop {

    /** Height of the line that shows where a tab will land. */
    private static final int LINE_HEIGHT = 2;

    private final Project project;
    private final TabGroupsTree tree;
    private final Runnable refresh;

    private TabDragAndDrop(@NotNull Project project, @NotNull TabGroupsTree tree, @NotNull Runnable refresh) {
        this.project = project;
        this.tree = tree;
        this.refresh = refresh;
    }

    /**
     * Installs drag and drop on the tree, except in a headless environment (tests), which has no drag source.
     *
     * @param refresh refreshes the tree right away, after a drop
     */
    static void install(@NotNull Project project, @NotNull TabGroupsTree tree, @NotNull Disposable parent,
                        @NotNull Runnable refresh) {
        if (GraphicsEnvironment.isHeadless()) return;
        TabDragAndDrop dragAndDrop = new TabDragAndDrop(project, tree, refresh);
        DnDSupport.createBuilder(tree)
                .setBeanProvider(info -> dragAndDrop.startDrag(info.getPoint()))
                .setImageProvider(info -> dragAndDrop.image(info.getPoint()))
                .setTargetChecker(dragAndDrop::update)
                .setDropHandler(dragAndDrop::drop)
                .setDisposableParent(parent)
                .install();
    }

    /** Tabs, groups and editor windows can be dragged, even if they cannot be dropped anywhere. */
    private @Nullable DnDDragStartBean startDrag(@NotNull Point point) {
        TreePath path = draggablePathAt(point);
        return path != null ? new DnDDragStartBean(new Dragged(path, blocked(path))) : null;
    }

    /** The dragged row as the tree shows it, to follow the mouse. */
    private @Nullable DnDImage image(@NotNull Point point) {
        TreePath path = draggablePathAt(point);
        if (path == null) return null;
        Pair<Image, Point> image = DnDAwareTree.getDragImage(tree, path, point);
        return new DnDImage(image.first, image.second);
    }

    private @Nullable TreePath draggablePathAt(@NotNull Point point) {
        TreePath path = tree.getPathForLocation(point.x, point.y);
        return path != null && TreeNodes.nodeOf(path.getLastPathComponent()) != null ? path : null;
    }

    /** Why the row of the path cannot be dropped on any shown row, or {@code null} if it can. */
    private @Nullable TabDrop.Blocked blocked(@NotNull TreePath path) {
        List<List<TabTreeNode>> rows = new ArrayList<>();
        for (int row = 0; row < tree.getRowCount(); row++) rows.add(TreeNodes.nodesOf(tree.getPathForRow(row)));
        return TabDrop.blocked(TreeNodes.nodesOf(path), rows, rules());
    }

    /**
     * Shows where the dragged row would land, or that it cannot be dropped there; for a row that cannot be dropped
     * anywhere, also why.
     */
    private boolean update(@NotNull DnDEvent event) {
        Target target = targetOf(event);
        if (target == null) {
            TabDrop.Blocked blocked = event.getAttachedObject() instanceof Dragged dragged ? dragged.blocked() : null;
            event.setDropPossible(false, blocked != null ? hint(blocked) : "");
            return true;
        }
        event.setDropPossible(true);
        Rectangle bounds = target.bounds();
        int left = tree.selectionStart();
        int width = tree.selectionEnd() - left;
        if (!(target.drop() instanceof TabDrop.MoveToWindow)) {
            int y = target.below() ? bounds.y + bounds.height - LINE_HEIGHT / 2 : bounds.y - LINE_HEIGHT / 2;
            event.setHighlighting(new RelativeRectangle(tree, new Rectangle(left, y, width, LINE_HEIGHT)),
                    DnDEvent.DropTargetHighlightingType.FILLED_RECTANGLE);
        } else {
            event.setHighlighting(new RelativeRectangle(tree, new Rectangle(left, bounds.y, width, bounds.height)),
                    DnDEvent.DropTargetHighlightingType.RECTANGLE);
        }
        return true;
    }

    private void drop(@NotNull DnDEvent event) {
        Target target = targetOf(event);
        event.hideHighlighter();
        if (target == null) return;
        switch (target.drop()) {
            case TabDrop.Sort sort -> {
                if (TreeNodes.nodeOf(tree.getModel().getRoot()) instanceof TabTreeNode root) {
                    CustomTabOrder.sort(project, sort, root);
                    refresh.run();
                }
            }
            case TabDrop.SortGroup sort -> {
                if (TreeNodes.nodeOf(tree.getModel().getRoot()) instanceof TabTreeNode root) {
                    CustomGroupOrder.sort(project, sort, root);
                    refresh.run();
                }
            }
            // Later, as the IDE would open the tabs in a new window if Shift is held during the drop.
            case TabDrop.MoveToWindow move -> ApplicationManager.getApplication().invokeLater(() -> {
                OpenTabs.moveTo(project, move);
                refresh.run();
            }, project.getDisposed());
        }
    }

    private static @Nls @NotNull String hint(@NotNull TabDrop.Blocked blocked) {
        return TabGroupsBundle.message(switch (blocked) {
            case SORTED_ALPHABETICALLY -> "dnd.blocked.sortedAlphabetically";
            case PINNED_TABS_FIRST -> "dnd.blocked.pinnedTabsFirst";
            case PINNED_GROUPS_FIRST -> "dnd.blocked.pinnedGroupsFirst";
            case NO_PLACE -> "dnd.blocked.noPlace";
        });
    }

    /**
     * The row under the mouse and what dropping there does; {@code null} if nothing. For a dragged group, a row within
     * a sibling group stands for that group, with the rows below it: the line goes above or below all of them.
     */
    private @Nullable Target targetOf(@NotNull DnDEvent event) {
        if (!(event.getAttachedObject() instanceof Dragged(TreePath source, TabDrop.Blocked blocked))
                || blocked != null) {
            return null;
        }
        Point point = event.getPoint();
        TreePath row = tree.getClosestPathForLocation(point.x, point.y);
        if (row == null || tree.getPathBounds(row) == null) return null;
        TreePath path = siblingGroupOf(source, row);
        Rectangle bounds = shownBounds(path);
        boolean below = point.y >= bounds.y + bounds.height / 2;
        TabDrop drop = TabDrop.of(TreeNodes.nodesOf(source), TreeNodes.nodesOf(path), below, rules());
        if (drop == null) return null;
        return new Target(drop, drop instanceof TabDrop.MoveToWindow ? windowBounds(path) : bounds, below);
    }

    /** For a dragged group, the sibling group that holds the row, if any; otherwise the row itself. */
    private static @NotNull TreePath siblingGroupOf(@NotNull TreePath source, @NotNull TreePath row) {
        TabTreeNode dragged = TreeNodes.nodeOf(source.getLastPathComponent());
        if (dragged == null || dragged.getKind() == TabTreeNode.Kind.FILE) return row;
        TreePath group = row;
        while (group.getPathCount() > source.getPathCount()) group = group.getParentPath();
        return source.getParentPath().equals(group.getParentPath()) ? group : row;
    }

    /**
     * The bounds of the shown rows of the editor window of the row, its node and the rows below it, as far as they are
     * in the visible part of the tree: the frame is drawn above the tool window, which does not cut it off.
     */
    private @NotNull Rectangle windowBounds(@NotNull TreePath path) {
        TreePath window = path;
        while (window.getPathCount() > 2) window = window.getParentPath();
        return shownBounds(window).intersection(tree.getVisibleRect());
    }

    /** The bounds of the row of the path and of the shown rows below it. */
    private @NotNull Rectangle shownBounds(@NotNull TreePath path) {
        Rectangle bounds = new Rectangle(tree.getPathBounds(path));
        for (int row = tree.getRowForPath(path) + 1; row < tree.getRowCount(); row++) {
            TreePath below = tree.getPathForRow(row);
            if (!path.isDescendant(below)) break;
            bounds.add(tree.getPathBounds(below));
        }
        return bounds;
    }

    private static TabDrop.Rules rules() {
        return new TabDrop.Rules(CustomTabOrder.isAllowed(),
                AdvancedSettings.getBoolean(EditorTabOption.KEEP_PINNED_TABS_FIRST),
                OrderSettings.getInstance().isPinnedGroupsFirst(), OpenTabs::isDetached);
    }

    /**
     * @param path    the path of the dragged row
     * @param blocked why it cannot be dropped anywhere, or {@code null} if it can
     */
    private record Dragged(@NotNull TreePath path, @Nullable TabDrop.Blocked blocked) {
    }

    /**
     * @param bounds the bounds of the row under the mouse (of a group with its shown rows), or of all rows of the
     *               editor window a tab moves to
     * @param below  whether the drop is below that row
     */
    private record Target(@NotNull TabDrop drop, @NotNull Rectangle bounds, boolean below) {
    }
}
