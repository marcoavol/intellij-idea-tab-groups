package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Node of the grouped tab tree: the root, an editor window (split), a module or directory group, or a single tab. */
public final class TabTreeNode {

    public enum Kind { ROOT, WINDOW, MODULE, DIRECTORY, FILE }

    private final Kind kind;
    private final String label;
    private final TabEntry entry;
    private final List<TabTreeNode> children = new ArrayList<>();

    private TabTreeNode(@NotNull Kind kind, @NotNull String label, @Nullable TabEntry entry) {
        this.kind = kind;
        this.label = label;
        this.entry = entry;
    }

    static TabTreeNode root() {
        return new TabTreeNode(Kind.ROOT, "", null);
    }

    static TabTreeNode group(@NotNull Kind kind, @NotNull String label) {
        return new TabTreeNode(kind, label, null);
    }

    static TabTreeNode file(@NotNull TabEntry entry) {
        return new TabTreeNode(Kind.FILE, entry.name(), entry);
    }

    public @NotNull Kind getKind() {
        return kind;
    }

    public @NotNull String getLabel() {
        return label;
    }

    /** The tab for {@link Kind#FILE} nodes, {@code null} for groups. */
    public @Nullable TabEntry getEntry() {
        return entry;
    }

    public @NotNull List<TabTreeNode> getChildren() {
        return Collections.unmodifiableList(children);
    }

    List<TabTreeNode> mutableChildren() {
        return children;
    }

    /** All tabs below this node (or the tab itself), in tree order. */
    public @NotNull List<TabEntry> getEntries() {
        List<TabEntry> result = new ArrayList<>();
        collectEntries(this, result);
        return result;
    }

    private static void collectEntries(TabTreeNode node, List<TabEntry> result) {
        if (node.entry != null) result.add(node.entry);
        for (TabTreeNode child : node.children) collectEntries(child, result);
    }

    /** Number of tabs below this node. */
    public int getFileCount() {
        if (kind == Kind.FILE) return 1;
        int count = 0;
        for (TabTreeNode child : children) count += child.getFileCount();
        return count;
    }

    @Override
    public String toString() {
        return label;
    }
}
