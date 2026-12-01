package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Stable identity of a node of the tree across rebuilds, used to keep its collapsed and selected state. Free of IDE
 * types so that it can be tested without a running platform.
 */
public final class NodeKeys {

    private NodeKeys() {
    }

    /**
     * The key of the last node of a path (the nodes from the root down to it).
     * <ul>
     *   <li>A module or directory group is identified by its editor window and its pin key, which holds its whole
     *       path, so it keeps its state when "Flatten View" is switched or when it is compacted.</li>
     *   <li>A tab is identified by the path above it and its file, so two tabs with the same name in one group
     *       stay apart.</li>
     *   <li>An editor window is identified by its window key, not its label, so a window keeps its state when an
     *       earlier window closes and the labels move up.</li>
     *   <li>Other nodes are identified by the kinds and labels of the path.</li>
     * </ul>
     */
    public static @NotNull String of(@NotNull List<TabTreeNode> path) {
        if (path.isEmpty()) return "";
        TabTreeNode last = path.get(path.size() - 1);
        boolean byPinKey = last.getPinKey() != null;
        StringBuilder key = new StringBuilder();
        for (TabTreeNode node : path) {
            if (node.getKind() == TabTreeNode.Kind.ROOT) continue;
            if (byPinKey && node != last && node.getKind() != TabTreeNode.Kind.WINDOW) continue;
            String id = node == last && byPinKey ? last.getPinKey()
                    : node.getKind() == TabTreeNode.Kind.WINDOW ? node.getWindowKey() : node.getLabel();
            key.append(node.getKind()).append(':').append(id).append('/');
        }
        TabEntry entry = last.getEntry();
        if (entry != null) key.append('#').append(entry.file());
        return key.toString();
    }
}
