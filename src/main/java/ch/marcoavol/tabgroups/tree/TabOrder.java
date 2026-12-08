package ch.marcoavol.tabgroups.tree;

import ch.marcoavol.tabgroups.settings.Sorting;
import com.intellij.openapi.util.text.NaturalComparator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

/**
 * How {@link TabTreeBuilder} orders the tabs within their group; the groups are ordered after {@link GroupOrder}.
 *
 * @param sorting     like <i>Sort By</i> in the Project view; {@link Sorting#CUSTOM} for the order of the tab bar, i.e.
 *                    the order in which the tabs are passed in
 * @param pinnedFirst <i>Keep pinned tabs on the left</i> (Advanced Settings): pinned tabs before the others
 * @param belowGroups <i>Folders Always on Top</i>: the tabs of a group after its subgroups, otherwise before them
 */
public record TabOrder(@NotNull Sorting sorting, boolean pinnedFirst, boolean belowGroups) {

    /** By name in natural order ("File2" before "File10"). */
    private static final Comparator<TabEntry> BY_NAME = Comparator.comparing(TabEntry::name, NaturalComparator.INSTANCE)
            .thenComparing(TabEntry::name);

    /** By name with pinned tabs first, below the groups. */
    public static final TabOrder DEFAULT = new TabOrder(Sorting.NAME, true, true);

    /** The order of the tabs, or {@code null} to keep the order in which they are passed in. */
    @Nullable Comparator<TabEntry> comparator() {
        return switch (sorting) {
            case NAME -> BY_NAME;
            case TYPE -> Comparator.comparing(TabEntry::type).thenComparing(BY_NAME);
            case NEWEST_FIRST -> Comparator.comparingLong(TabEntry::modified).reversed().thenComparing(BY_NAME);
            case OLDEST_FIRST -> Comparator.comparingLong(TabEntry::modified).thenComparing(BY_NAME);
            case CUSTOM -> null;
        };
    }
}
