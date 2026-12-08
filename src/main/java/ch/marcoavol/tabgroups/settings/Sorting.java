package ch.marcoavol.tabgroups.settings;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.PropertyKey;

/**
 * How the tabs or the groups are sorted in the tree (see {@link OrderSettings}), like <i>Sort By</i> in the Project
 * view, or in a custom order.
 *
 * @param textKey the text in {@code TabGroupsBundle}, the same as in the Project view
 */
public enum Sorting {
    /** By name in natural order ("File2" before "File10"). */
    NAME("settings.sorting.name"),
    /** Tabs by file type as the Project view sorts them, then by name; not for groups, which have no type. */
    TYPE("settings.sorting.type"),
    /** By modification time, the newest first: of a group, that of its tab changed last; then by name. */
    NEWEST_FIRST("settings.sorting.newestFirst"),
    /** By modification time, the oldest first; then by name. */
    OLDEST_FIRST("settings.sorting.oldestFirst"),
    /** In the order they were dragged into: for tabs the order of the tab bar, for groups the plugin's own. */
    CUSTOM("settings.sorting.custom");

    private final String textKey;

    Sorting(@NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String textKey) {
        this.textKey = textKey;
    }

    public @NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String textKey() {
        return textKey;
    }
}
