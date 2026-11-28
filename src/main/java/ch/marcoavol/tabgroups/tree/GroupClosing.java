package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which tabs the close actions of a group node close. Free of IDE types so that it can be tested without a running
 * platform. Pinned tabs and pinned groups are never closed by these bulk actions. Like the editor tab bar's "Close Other Tabs" / "Close All Tabs", which act
 * only on their own editor window, "other" and "all" stay within the group's editor window (split).
 *
 * <p>A group is given as its tree path: the nodes from the root down to the group itself.
 */
public final class GroupClosing {

    private GroupClosing() {
    }

    /** "Close Other Groups": the tabs of the group's editor window outside the group. */
    public static @NotNull List<TabEntry> others(@NotNull List<TabTreeNode> path) {
        List<TabEntry> inGroup = last(path).getEntries();
        return unpinned(scope(path).getClosableEntries().stream().filter(entry -> !inGroup.contains(entry)).toList());
    }

    /** "Close All Groups": all tabs of the group's editor window, except those of pinned groups (the group's own too). */
    public static @NotNull List<TabEntry> all(@NotNull List<TabTreeNode> path) {
        return unpinned(scope(path).getClosableEntries());
    }

    /**
     * "Close Unmodified Tabs in Group": the tabs of the group without unsaved changes. Like "Close Group", this acts on
     * the group itself even if it is pinned, but skips its pinned subgroups.
     */
    public static @NotNull List<TabEntry> unmodified(@NotNull List<TabTreeNode> path,
                                                     @NotNull Predicate<TabEntry> modified) {
        return unpinned(last(path).getClosableEntries().stream().filter(modified.negate()).toList());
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
        return unpinned(result);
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

    private static @NotNull List<TabEntry> unpinned(@NotNull List<TabEntry> entries) {
        return entries.stream().filter(entry -> !entry.pinned()).toList();
    }
}
