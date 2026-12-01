package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What dropping a dragged row of the tree on another row does. A tab can be sorted within its group (without
 * grouping, within its editor window), like in the tab bar. Free of IDE types so that it can be tested without a
 * running platform.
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
     * @param sortingAllowed whether tabs can be sorted by hand: not while the IDE keeps them sorted alphabetically
     * @param pinnedFirst    <i>Keep pinned tabs on the left</i>: pinned tabs stay before the others
     */
    record Rules(boolean sortingAllowed, boolean pinnedFirst) {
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
        if (dragged.getKind() == TabTreeNode.Kind.FILE && over.getKind() == TabTreeNode.Kind.FILE) {
            return sort(source, target, below, rules);
        }
        return null;
    }

    /** Only among the tabs of one group, and with pinned tabs first, only among pinned or among other tabs. */
    private static @Nullable Sort sort(List<TabTreeNode> source, List<TabTreeNode> target, boolean below, Rules rules) {
        TabTreeNode group = source.get(source.size() - 2);
        if (!rules.sortingAllowed() || group != target.get(target.size() - 2)) return null;
        TabEntry dragged = source.get(source.size() - 1).getEntry();
        TabEntry over = target.get(target.size() - 1).getEntry();
        if (dragged == null || over == null || (rules.pinnedFirst() && dragged.pinned() != over.pinned())) return null;
        List<TabTreeNode> siblings = group.getChildren();
        int from = siblings.indexOf(source.get(source.size() - 1));
        int to = siblings.indexOf(target.get(target.size() - 1)) + (below ? 1 : 0);
        return to == from || to == from + 1 ? null : new Sort(dragged, over, below);
    }
}
