package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.EditorTabOption;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.dnd.DnDDragStartBean;
import com.intellij.ide.dnd.DnDEvent;
import com.intellij.ide.dnd.DnDSupport;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.options.advanced.AdvancedSettings;
import com.intellij.openapi.project.Project;
import com.intellij.ui.awt.RelativeRectangle;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.tree.TreePath;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;

/**
 * Drag and drop in the tree, like in the tab bar ({@link TabDrop} decides what a drop does): a tab is dragged to
 * another place in its group, or without grouping in its editor window, and a line shows where it will land; a tab or
 * group dropped on any row of another editor window moves there, and a frame marks the rows of that window. The order and the
 * windows are the IDE's own (see {@link OpenTabs#sort} and {@link OpenTabs#moveTo}), so the tab bar follows.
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
                .setTargetChecker(dragAndDrop::update)
                .setDropHandler(dragAndDrop::drop)
                .setDisposableParent(parent)
                .install();
    }

    /** Tabs and module or directory groups can be dragged; the dragged object is the path of their row. */
    private @Nullable DnDDragStartBean startDrag(@NotNull Point point) {
        TreePath path = tree.getPathForLocation(point.x, point.y);
        TabTreeNode node = path != null ? TreeNodes.nodeOf(path.getLastPathComponent()) : null;
        return node != null && node.getKind() != TabTreeNode.Kind.WINDOW ? new DnDDragStartBean(path) : null;
    }

    /** Shows where the dragged row would land, or that it cannot be dropped there. */
    private boolean update(@NotNull DnDEvent event) {
        Target target = targetOf(event);
        if (target == null) {
            event.setDropPossible(false, "");
            return true;
        }
        event.setDropPossible(true);
        Rectangle bounds = target.bounds();
        int left = tree.selectionStart();
        int width = tree.selectionEnd() - left;
        if (target.drop() instanceof TabDrop.Sort) {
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
                ManualTabOrder.sort(project, sort);
                refresh.run();
            }
            // Later, as the IDE would open the tabs in a new window if Shift is held during the drop.
            case TabDrop.MoveToWindow move -> ApplicationManager.getApplication().invokeLater(() -> {
                OpenTabs.moveTo(project, move);
                refresh.run();
            }, project.getDisposed());
        }
    }

    /** The row under the mouse and what dropping there does; {@code null} if nothing. */
    private @Nullable Target targetOf(@NotNull DnDEvent event) {
        if (!(event.getAttachedObject() instanceof TreePath source)) return null;
        Point point = event.getPoint();
        TreePath path = tree.getClosestPathForLocation(point.x, point.y);
        Rectangle bounds = path != null ? tree.getPathBounds(path) : null;
        if (bounds == null) return null;
        boolean below = point.y >= bounds.y + bounds.height / 2;
        TabDrop drop = TabDrop.of(TreeNodes.nodesOf(source), TreeNodes.nodesOf(path), below, rules());
        if (drop == null) return null;
        return new Target(drop, drop instanceof TabDrop.MoveToWindow ? windowBounds(path) : bounds, below);
    }

    /**
     * The bounds of the shown rows of the editor window of the row, its node and the rows below it, as far as they are
     * in the visible part of the tree: the frame is drawn above the tool window, which does not cut it off.
     */
    private @NotNull Rectangle windowBounds(@NotNull TreePath path) {
        TreePath window = path;
        while (window.getPathCount() > 2) window = window.getParentPath();
        Rectangle bounds = new Rectangle(tree.getPathBounds(window));
        for (int row = tree.getRowForPath(window) + 1; row < tree.getRowCount(); row++) {
            TreePath below = tree.getPathForRow(row);
            if (!window.isDescendant(below)) break;
            bounds.add(tree.getPathBounds(below));
        }
        return bounds.intersection(tree.getVisibleRect());
    }

    private static TabDrop.Rules rules() {
        return new TabDrop.Rules(ManualTabOrder.isAllowed(),
                AdvancedSettings.getBoolean(EditorTabOption.KEEP_PINNED_TABS_FIRST), OpenTabs::isDetached);
    }

    /**
     * @param bounds the bounds of the row under the mouse, or of all rows of the editor window a tab moves to
     * @param below  whether the drop is below that row
     */
    private record Target(@NotNull TabDrop drop, @NotNull Rectangle bounds, boolean below) {
    }
}
