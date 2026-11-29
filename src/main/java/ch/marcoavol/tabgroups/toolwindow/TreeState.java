package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.JTree;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.entryOf;
import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.keyOf;

/**
 * What the user changed in the tree and keeps across rebuilds: the groups they collapsed (everything else is shown
 * expanded) and the selection, which follows the current editor tab.
 */
final class TreeState {

    private final Project project;
    private final JTree tree;
    /** Keys of group nodes the user collapsed; everything else is shown expanded. */
    private final Set<String> collapsedGroups = new HashSet<>();
    /** Set while the tree is rebuilt, so that its own expansion changes are not taken as the user's. */
    private boolean updating;
    /** Tree key of the current editor tab at the last refresh; the selection follows it only when it changes. */
    private @Nullable String lastCurrentTabKey;

    TreeState(@NotNull Project project, @NotNull JTree tree) {
        this.project = project;
        this.tree = tree;
        tree.addTreeExpansionListener(new ExpansionTracker());
    }

    /**
     * Rebuilds the tree with {@code setRoot}, which sets the new root of the model and returns it, then restores
     * the expansion and the selection.
     */
    void rebuild(@NotNull Supplier<DefaultMutableTreeNode> setRoot) {
        TreePath selected = tree.getSelectionPath();
        String selectedKey = selected != null ? keyOf(selected) : null;
        updating = true;
        try {
            DefaultMutableTreeNode root = setRoot.get();
            restoreExpansion(root);
            restoreSelection(root, selectedKey);
        } finally {
            updating = false;
        }
    }

    private void restoreExpansion(DefaultMutableTreeNode root) {
        Enumeration<TreeNode> nodes = root.preorderEnumeration();
        while (nodes.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            if (node == root || node.isLeaf()) continue;
            TreePath path = new TreePath(node.getPath());
            if (!isCollapsedByUser(path)) tree.expandPath(path);
        }
    }

    private boolean isCollapsedByUser(TreePath path) {
        for (TreePath p = path; p != null && p.getPathCount() > 1; p = p.getParentPath()) {
            if (collapsedGroups.contains(keyOf(p))) return true;
        }
        return false;
    }

    /**
     * Follows the current editor tab when it changed since the last refresh; otherwise keeps what the user
     * selected in the tree (e.g. a group whose context menu is open), so a refresh does not steal the selection.
     */
    private void restoreSelection(DefaultMutableTreeNode root, @Nullable String previouslySelectedKey) {
        TreePath current = null;
        TreePath previous = null;
        Enumeration<TreeNode> nodes = root.preorderEnumeration();
        while (nodes.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            if (node == root) continue;
            TreePath path = new TreePath(node.getPath());
            TabEntry entry = entryOf(node);
            if (current == null && entry != null && OpenTabs.isCurrent(project, entry)) current = path;
            if (previous == null && previouslySelectedKey != null && previouslySelectedKey.equals(keyOf(path))) {
                previous = path;
            }
        }

        String currentKey = current != null ? keyOf(current) : null;
        boolean currentChanged = !Objects.equals(currentKey, lastCurrentTabKey);
        lastCurrentTabKey = currentKey;

        TreePath toSelect = currentChanged || previous == null ? current : previous;
        if (toSelect == null) {
            tree.clearSelection();
            return;
        }
        tree.setSelectionPath(toSelect);
        if (toSelect == current && currentChanged) tree.scrollPathToVisible(toSelect);
    }

    private final class ExpansionTracker implements TreeExpansionListener {
        @Override
        public void treeExpanded(TreeExpansionEvent event) {
            if (!updating) collapsedGroups.remove(keyOf(event.getPath()));
        }

        @Override
        public void treeCollapsed(TreeExpansionEvent event) {
            if (!updating) collapsedGroups.add(keyOf(event.getPath()));
        }
    }
}
