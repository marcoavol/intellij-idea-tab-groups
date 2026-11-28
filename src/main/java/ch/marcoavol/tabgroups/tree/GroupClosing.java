package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which tabs the close actions of the tree close: those of a group node and "Close All Above / Below" of a tab. Free of
 * IDE types so that it can be tested without a running platform. Pinned tabs are never closed, and pinned subgroups
 * are skipped (see {@link TabTreeNode#getClosableEntries()}). Like the editor tab bar's "Close Other Tabs" /
 * "Close All Tabs", which act only on their own editor window, "other" and "all" stay within the group's editor
 * window (split).
 *
 * <p>A group is given as its tree path: the nodes from the root down to the group itself.
 */
public final class GroupClosing {

    private GroupClosing() {
    }

    /**
     * "Close Group" (also the × and Delete): the tabs of the group except pinned tabs and those of pinned subgroups.
     * Being pinned itself does not protect the group when it is closed directly.
     */
    public static @NotNull List<TabEntry> group(@NotNull TabTreeNode group) {
        return group.getClosableEntries();
    }

    /**
     * "Close All Above / Below" of a tab: the unpinned tabs before or after it among the tabs of its group, in tree
     * order (subgroups are left alone). {@code null} if the tab is not among the given siblings.
     */
    public static @Nullable List<TabEntry> siblingTabs(@NotNull List<TabEntry> siblings, @NotNull TabEntry tab,
                                                       boolean above) {
        int index = siblings.indexOf(tab);
        if (index < 0) return null;
        List<TabEntry> range = above ? siblings.subList(0, index) : siblings.subList(index + 1, siblings.size());
        return range.stream().filter(sibling -> !sibling.pinned()).toList();
    }

    /** "Close Other Groups": the tabs of the group's editor window outside the group. */
    public static @NotNull List<TabEntry> others(@NotNull List<TabTreeNode> path) {
        List<TabEntry> inGroup = last(path).getEntries();
        return scope(path).getClosableEntries().stream().filter(entry -> !inGroup.contains(entry)).toList();
    }

    /** "Close All Groups": all tabs of the group's editor window, except those of pinned groups (the group's own too). */
    public static @NotNull List<TabEntry> all(@NotNull List<TabTreeNode> path) {
        return scope(path).getClosableEntries();
    }

    /**
     * "Close Unmodified Tabs in Group": the tabs of the group without unsaved changes. Like "Close Group", this acts on
     * the group itself even if it is pinned, but skips its pinned subgroups.
     */
    public static @NotNull List<TabEntry> unmodified(@NotNull List<TabTreeNode> path,
                                                     @NotNull Predicate<TabEntry> modified) {
        return last(path).getClosableEntries().stream().filter(modified.negate()).toList();
    }

    /**
     * "Close Groups Above / Below": the tabs of the sibling groups above or below the group. Tabs on the same level
     * stay open, just as "Close All Above / Below" of a tab leaves the subgroups alone. Pinned groups stay open too.
     */
    public static @NotNull List<TabEntry> siblingGroups(@NotNull List<TabTreeNode> path, boolean above) {
        if (path.size() < 2) return List.of();
        TabTreeNode group = last(path);
        List<TabTreeNode> groups = path.get(path.size() - 2).getChildren().stream()
                .filter(node -> node.getEntry() == null)
                .toList();
        int index = groups.indexOf(group);
        if (index < 0) return List.of();
        List<TabEntry> result = new ArrayList<>();
        for (TabTreeNode sibling : above ? groups.subList(0, index) : groups.subList(index + 1, groups.size())) {
            if (!sibling.isPinned()) result.addAll(sibling.getClosableEntries());
        }
        return result;
    }

    /** The innermost editor window node on the path, or the root when there are no split editors. */
    private static @NotNull TabTreeNode scope(@NotNull List<TabTreeNode> path) {
        for (int i = path.size() - 1; i >= 0; i--) {
            if (path.get(i).getKind() == TabTreeNode.Kind.WINDOW) return path.get(i);
        }
        return path.get(0);
    }

    private static @NotNull TabTreeNode last(@NotNull List<TabTreeNode> path) {
        return path.get(path.size() - 1);
    }
}
