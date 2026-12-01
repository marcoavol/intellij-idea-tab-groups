package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.EditorTabOption;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.dnd.DnDDragStartBean;
import com.intellij.ide.dnd.DnDEvent;
import com.intellij.ide.dnd.DnDSupport;
import com.intellij.openapi.Disposable;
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
 * Drag and drop in the tree, like in the tab bar: a tab is dragged to another place in its group, or without grouping
 * in its editor window ({@link TabDrop} decides what a drop does). A line shows where it will land. The order is the
 * IDE's own (see {@link OpenTabs#sort}), so the tab bar follows.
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

    /** Tabs can be dragged; the dragged object is the path of their row. */
    private @Nullable DnDDragStartBean startDrag(@NotNull Point point) {
        TreePath path = tree.getPathForLocation(point.x, point.y);
        TabTreeNode node = path != null ? TreeNodes.nodeOf(path.getLastPathComponent()) : null;
        return node != null && node.getKind() == TabTreeNode.Kind.FILE ? new DnDDragStartBean(path) : null;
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
        int y = target.below() ? bounds.y + bounds.height - LINE_HEIGHT / 2 : bounds.y - LINE_HEIGHT / 2;
        event.setHighlighting(new RelativeRectangle(tree, new Rectangle(left, y, tree.selectionEnd() - left, LINE_HEIGHT)),
                DnDEvent.DropTargetHighlightingType.FILLED_RECTANGLE);
        return true;
    }

    private void drop(@NotNull DnDEvent event) {
        Target target = targetOf(event);
        event.hideHighlighter();
        if (target != null && target.drop() instanceof TabDrop.Sort sort) {
            ManualTabOrder.sort(project, sort);
            refresh.run();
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
        return drop != null ? new Target(drop, bounds, below) : null;
    }

    private static TabDrop.Rules rules() {
        return new TabDrop.Rules(ManualTabOrder.isAllowed(),
                AdvancedSettings.getBoolean(EditorTabOption.KEEP_PINNED_TABS_FIRST));
    }

    /**
     * @param bounds the bounds of the row under the mouse
     * @param below  whether the drop is below that row
     */
    private record Target(@NotNull TabDrop drop, @NotNull Rectangle bounds, boolean below) {
    }
}
