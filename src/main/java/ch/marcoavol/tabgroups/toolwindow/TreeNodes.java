package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.NodeKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;
import java.util.ArrayList;
import java.util.List;

/** Between the {@link TabTreeNode}s and the Swing nodes of the tool window's tree, which carry them as user object. */
final class TreeNodes {

    private TreeNodes() {
    }

    static @Nullable TabTreeNode nodeOf(Object value) {
        return value instanceof DefaultMutableTreeNode treeNode && treeNode.getUserObject() instanceof TabTreeNode node ? node : null;
    }

    static @Nullable TabEntry entryOf(@Nullable Object node) {
        TabTreeNode tabNode = nodeOf(node);
        return tabNode != null ? tabNode.getEntry() : null;
    }

    /** The nodes of a tree path, from the root down. */
    static @NotNull List<TabTreeNode> nodesOf(@NotNull TreePath path) {
        List<TabTreeNode> nodes = new ArrayList<>();
        for (Object component : path.getPath()) {
            TabTreeNode node = nodeOf(component);
            if (node != null) nodes.add(node);
        }
        return nodes;
    }

    /** Stable identity of a node (group or tab) across rebuilds (see {@link NodeKeys}). */
    static String keyOf(TreePath path) {
        return NodeKeys.of(nodesOf(path));
    }

    static DefaultMutableTreeNode toSwing(TabTreeNode node) {
        DefaultMutableTreeNode swingNode = new DefaultMutableTreeNode(node, !node.getChildren().isEmpty());
        for (TabTreeNode child : node.getChildren()) swingNode.add(toSwing(child));
        return swingNode;
    }
}
