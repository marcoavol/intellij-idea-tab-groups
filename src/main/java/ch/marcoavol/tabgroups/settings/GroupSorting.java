package ch.marcoavol.tabgroups.settings;

/** How the groups are sorted among their siblings on every level of the tree (see {@link GroupOrderSettings}). */
public enum GroupSorting {
    /**
     * Like the top-level nodes of the Project view: the project's groups first, then those of areas such as
     * <i>External Libraries</i>, those of no module last, each by name.
     */
    PROJECT_TREE,
    /** By name only, wherever a group belongs. */
    ALPHABETICAL,
    /** In the order the groups were dragged into; groups that were not there yet come last, in project tree order. */
    MANUAL
}
