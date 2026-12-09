package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * What dropping a dragged row of the tree on another row does. A tab can be sorted within its group (without
 * grouping, within its editor window), like in the tab bar, and a group among the groups of its parent. A tab, a group
 * or all tabs of an editor window can be moved to another editor window by dropping it on any row of that window: its
 * node or a row below it. Free of IDE types so that it can be tested without a running platform.
 */
public sealed interface TabDrop {

    /**
     * Puts the tab {@code source} right before or after the tab {@code target} in their editor window. As a group shows
     * part of its window's tabs in their order, the tab lands at that place in its group as well.
     */
    record Sort(@NotNull TabEntry source, @NotNull TabEntry target, boolean after) implements TabDrop {

        /** The files of the editor window in their order after the drop, given their order before. */
        public @NotNull List<Object> apply(@NotNull List<?> files) {
            List<Object> result = new ArrayList<>(files);
            if (!result.remove(source.file())) return result;
            int index = result.indexOf(target.file());
            if (index < 0) return new ArrayList<>(files);
            result.add(after ? index + 1 : index, source.file());
            return result;
        }
    }

    /**
     * Puts the group with the pin key {@code source} right before or after the group {@code target}, its sibling. The
     * order is that of all groups, as one list of pin keys (see {@link TabTreeNode#getPinKey()}), which is the same in
     * every editor window.
     */
    record SortGroup(@NotNull String source, @NotNull String target, boolean after) implements TabDrop {

        /** The pin keys of the groups in their order after the drop, given their order before. */
        public @NotNull List<String> apply(@NotNull Collection<String> groups) {
            List<String> result = new ArrayList<>(groups);
            if (!result.remove(source)) return result;
            int index = result.indexOf(target);
            if (index < 0) return new ArrayList<>(groups);
            result.add(after ? index + 1 : index, source);
            return result;
        }
    }

    /**
     * Moves the tabs to the editor window {@code window}, at the end of its tabs.
     *
     * @param entries the tabs of the dragged row, all of one other editor window
     */
    record MoveToWindow(@NotNull List<TabEntry> entries, @NotNull Object window) implements TabDrop {
    }

    /**
     * @param sortingAllowed    whether tabs can be sorted by hand: not while the IDE keeps them sorted alphabetically
     * @param pinnedFirst       <i>Keep pinned tabs on the left</i>: pinned tabs stay before the others
     * @param pinnedGroupsFirst <i>Sort pinned groups first</i>: pinned groups stay before the others
     * @param detached          whether a tab is in a detached window, which takes no dropped tabs
     */
    record Rules(boolean sortingAllowed, boolean pinnedFirst, boolean pinnedGroupsFirst,
                 @NotNull Predicate<TabEntry> detached) {
    }

    /**
     * @param source the nodes from the root down to the dragged row
     * @param target the nodes from the root down to the row under the mouse
     * @param below  whether the mouse is in the lower half of that row
     * @return what dropping there does, or {@code null} if it does nothing or is not possible
     */
    static @Nullable TabDrop of(@NotNull List<TabTreeNode> source, @NotNull List<TabTreeNode> target, boolean below,
                                @NotNull Rules rules) {
        if (source.size() < 2 || target.size() < 2) return null;
        TabTreeNode dragged = source.get(source.size() - 1);
        TabTreeNode over = target.get(target.size() - 1);
        TabTreeNode overWindow = target.get(1);
        if (overWindow.getKind() == TabTreeNode.Kind.WINDOW && source.get(1) != overWindow) {
            return moveToWindow(source, overWindow, rules);
        }
        if (dragged.getKind() == TabTreeNode.Kind.FILE && over.getKind() == TabTreeNode.Kind.FILE) {
            return sort(source, target, below, rules);
        }
        if (isGroup(dragged) && isGroup(over)) return sortGroup(source, target, below, rules);
        return null;
    }

    /** Why a dragged row cannot be dropped anywhere, for a hint while it is dragged. */
    enum Blocked { SORTED_ALPHABETICALLY, PINNED_TABS_FIRST, PINNED_GROUPS_FIRST, NO_PLACE }

    /**
     * @param source  the nodes from the root down to the dragged row
     * @param targets for each shown row, the nodes from the root down to it
     * @return why dropping the dragged row on any of the rows does nothing, or {@code null} if it can be dropped
     */
    static @Nullable Blocked blocked(@NotNull List<TabTreeNode> source, @NotNull List<List<TabTreeNode>> targets,
                                     @NotNull Rules rules) {
        if (canDrop(source, targets, rules)) return null;
        boolean tab = source.get(source.size() - 1).getKind() == TabTreeNode.Kind.FILE;
        if (tab && !rules.sortingAllowed() && canDrop(source, targets,
                new Rules(true, rules.pinnedFirst(), rules.pinnedGroupsFirst(), rules.detached()))) {
            return Blocked.SORTED_ALPHABETICALLY;
        }
        if (tab && rules.pinnedFirst() && canDrop(source, targets,
                new Rules(rules.sortingAllowed(), false, rules.pinnedGroupsFirst(), rules.detached()))) {
            return Blocked.PINNED_TABS_FIRST;
        }
        if (!tab && rules.pinnedGroupsFirst() && canDrop(source, targets,
                new Rules(rules.sortingAllowed(), rules.pinnedFirst(), false, rules.detached()))) {
            return Blocked.PINNED_GROUPS_FIRST;
        }
        return Blocked.NO_PLACE;
    }

    private static boolean canDrop(List<TabTreeNode> source, List<List<TabTreeNode>> targets, Rules rules) {
        return targets.stream().anyMatch(target -> of(source, target, false, rules) != null
                || of(source, target, true, rules) != null);
    }

    private static boolean isGroup(TabTreeNode node) {
        return node.getKind() == TabTreeNode.Kind.MODULE || node.getKind() == TabTreeNode.Kind.DIRECTORY;
    }

    /** Tabs, groups and editor windows to another editor window, unless that is a detached window. */
    private static @Nullable MoveToWindow moveToWindow(List<TabTreeNode> source, TabTreeNode window, Rules rules) {
        List<TabEntry> windowTabs = window.getEntries();
        if (windowTabs.isEmpty() || rules.detached().test(windowTabs.get(0))) return null;
        List<TabEntry> entries = source.get(source.size() - 1).getEntries();
        return entries.isEmpty() ? null : new MoveToWindow(entries, windowTabs.get(0).window());
    }

    /** Only among the tabs of one group, and with pinned tabs first, only among pinned or among other tabs. */
    private static @Nullable Sort sort(List<TabTreeNode> source, List<TabTreeNode> target, boolean below, Rules rules) {
        TabTreeNode group = source.get(source.size() - 2);
        if (!rules.sortingAllowed() || group != target.get(target.size() - 2)) return null;
        TabEntry dragged = source.get(source.size() - 1).getEntry();
        TabEntry over = target.get(target.size() - 1).getEntry();
        if (dragged == null || over == null || (rules.pinnedFirst() && dragged.pinned() != over.pinned())) return null;
        return movesAway(source, target, below) ? new Sort(dragged, over, below) : null;
    }

    /**
     * Only among the groups of one parent, and with pinned groups first, only among pinned or among other groups. The
     * tabs of the parent come after its groups, so a group cannot be dropped among them.
     */
    private static @Nullable SortGroup sortGroup(List<TabTreeNode> source, List<TabTreeNode> target, boolean below,
                                                 Rules rules) {
        if (source.get(source.size() - 2) != target.get(target.size() - 2)) return null;
        TabTreeNode dragged = source.get(source.size() - 1);
        TabTreeNode over = target.get(target.size() - 1);
        if (rules.pinnedGroupsFirst() && dragged.isPinned() != over.isPinned()) return null;
        String draggedKey = dragged.getPinKey();
        String overKey = over.getPinKey();
        if (draggedKey == null || overKey == null) return null;
        return movesAway(source, target, below) ? new SortGroup(draggedKey, overKey, below) : null;
    }

    /** Whether dropping the dragged row before or after its sibling under the mouse puts it at another place. */
    private static boolean movesAway(List<TabTreeNode> source, List<TabTreeNode> target, boolean below) {
        List<TabTreeNode> siblings = source.get(source.size() - 2).getChildren();
        int from = siblings.indexOf(source.get(source.size() - 1));
        int to = siblings.indexOf(target.get(target.size() - 1)) + (below ? 1 : 0);
        return to != from && to != from + 1;
    }
}
