package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Node of the grouped tab tree: the root, an editor window (split), a module or directory group, or a single tab. */
public final class TabTreeNode {

    public enum Kind { ROOT, WINDOW, MODULE, DIRECTORY, FILE }

    private final Kind kind;
    private final String label;
    private final TabEntry entry;
    private final String pinKey;
    private final boolean pinned;
    private final String windowKey;
    private final List<TabTreeNode> children = new ArrayList<>();

    private TabTreeNode(@NotNull Kind kind, @NotNull String label, @Nullable TabEntry entry,
                        @Nullable String pinKey, boolean pinned, @Nullable String windowKey) {
        this.kind = kind;
        this.label = label;
        this.entry = entry;
        this.pinKey = pinKey;
        this.pinned = pinned;
        this.windowKey = windowKey;
    }

    static TabTreeNode root() {
        return new TabTreeNode(Kind.ROOT, "", null, null, false, null);
    }

    static TabTreeNode window(@NotNull String label, @Nullable String windowKey) {
        return new TabTreeNode(Kind.WINDOW, label, null, null, false, windowKey);
    }

    static TabTreeNode group(@NotNull Kind kind, @NotNull String label, @Nullable String pinKey, boolean pinned) {
        return new TabTreeNode(kind, label, null, pinKey, pinned, null);
    }

    static TabTreeNode file(@NotNull TabEntry entry) {
        return new TabTreeNode(Kind.FILE, entry.name(), entry, null, false, null);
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

    /**
     * Identity of a module or directory group for pinning: its module and directory labels, without the editor
     * window (splits are not persistent), so the group is pinned in every window. {@code null} for other nodes.
     */
    public @Nullable String getPinKey() {
        return pinKey;
    }

    /** Identity of an editor window node (see {@link TabEntry#windowKey()}); {@code null} for other nodes. */
    public @Nullable String getWindowKey() {
        return windowKey;
    }

    /** Whether this is a pinned group. Pinning a group does not change the pinned state of its tabs. */
    public boolean isPinned() {
        return pinned;
    }

    /** Whether a tab or group comes first among its siblings because it is pinned. */
    boolean isPinnedTabOrGroup() {
        return entry != null ? entry.pinned() : pinned;
    }

    /**
     * The tabs that closing this group closes: all tabs below it except pinned tabs and the tabs of pinned
     * subgroups. Being pinned itself does not protect the group when it is closed directly.
     */
    public @NotNull List<TabEntry> getClosableEntries() {
        List<TabEntry> result = new ArrayList<>();
        collectClosable(this, result);
        return result;
    }

    private static void collectClosable(TabTreeNode node, List<TabEntry> result) {
        if (node.entry != null && !node.entry.pinned()) result.add(node.entry);
        for (TabTreeNode child : node.children) {
            if (!child.pinned) collectClosable(child, result);
        }
    }

    /** Pin keys of this node and all groups below it, in tree order. */
    public @NotNull Set<String> getPinKeys() {
        Set<String> result = new LinkedHashSet<>();
        collectPinKeys(this, result);
        return result;
    }

    private static void collectPinKeys(TabTreeNode node, Set<String> result) {
        if (node.pinKey != null) result.add(node.pinKey);
        for (TabTreeNode child : node.children) collectPinKeys(child, result);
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
