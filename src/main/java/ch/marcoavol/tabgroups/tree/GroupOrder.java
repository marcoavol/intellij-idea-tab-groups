package ch.marcoavol.tabgroups.tree;

import ch.marcoavol.tabgroups.settings.GroupSorting;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * How {@link TabTreeBuilder} orders the groups among their siblings, after the plugin's Group Order settings.
 *
 * @param sorting     by project tree, by name or by hand
 * @param pinnedFirst <i>Sort pinned groups first</i>: pinned groups before the others
 * @param manualOrder pin keys (see {@link TabTreeNode#getPinKey()}) of the groups in their manual order, used with
 *                    {@link GroupSorting#MANUAL}
 */
public record GroupOrder(@NotNull GroupSorting sorting, boolean pinnedFirst, @NotNull List<String> manualOrder) {

    /** As the Project view, with pinned groups first. */
    public static final GroupOrder DEFAULT = new GroupOrder(GroupSorting.PROJECT_TREE, true, List.of());

    /** The place of the group in the manual order; groups that are not in it come after all others. */
    int manualPlace(@NotNull TabTreeNode group) {
        int index = manualOrder.indexOf(group.getPinKey());
        return index < 0 ? Integer.MAX_VALUE : index;
    }
}
