package ch.marcoavol.tabgroups.tree;

import ch.marcoavol.tabgroups.settings.Sorting;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * How {@link TabTreeBuilder} orders the groups among their siblings, after the plugin's Group Order settings.
 *
 * @param sorting     like <i>Sort By</i> in the Project view (a group's modification time is that of its tab changed
 *                    last), or {@link Sorting#CUSTOM}
 * @param pinnedFirst <i>Sort pinned groups first</i>: pinned groups before the others
 * @param customOrder pin keys (see {@link TabTreeNode#getPinKey()}) of the groups in their custom order, used with
 *                    {@link Sorting#CUSTOM}
 */
public record GroupOrder(@NotNull Sorting sorting, boolean pinnedFirst, @NotNull List<String> customOrder) {

    /** By name, with pinned groups first. */
    public static final GroupOrder DEFAULT = new GroupOrder(Sorting.NAME, true, List.of());

    /** The place of the group in the custom order; groups that are not in it come after all others. */
    int customPlace(@NotNull TabTreeNode group) {
        int index = customOrder.indexOf(group.getPinKey());
        return index < 0 ? Integer.MAX_VALUE : index;
    }
}
