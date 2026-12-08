package ch.marcoavol.tabgroups.tree;

/**
 * How {@link TabTreeBuilder} orders the tabs within their group, after the IDE's Editor Tabs settings; the groups are
 * ordered after {@link GroupOrder}.
 *
 * @param alphabetical <i>Sort tabs alphabetically</i>: by name (natural order, "File2" before "File10"); otherwise in
 *                     the order of the tab bar, i.e. the order in which the tabs are passed in
 * @param pinnedFirst  <i>Keep pinned tabs on the left</i> (Advanced Settings): pinned tabs before the others
 */
public record TabOrder(boolean alphabetical, boolean pinnedFirst) {

    /** By name with pinned tabs first. */
    public static final TabOrder DEFAULT = new TabOrder(true, true);
}
