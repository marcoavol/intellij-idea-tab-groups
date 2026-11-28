package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.actionSystem.DataKey;

import java.util.List;

/** Data the Tab Groups tree provides to actions. */
public final class TabGroupsDataKeys {

    /** Tabs below the selected group node; absent when a single tab (or nothing) is selected. */
    public static final DataKey<List<TabEntry>> SELECTED_GROUP_TABS = DataKey.create("TabGroups.selectedGroupTabs");

    /** The selected group node; absent when a single tab (or nothing) is selected. */
    public static final DataKey<TabTreeNode> SELECTED_GROUP = DataKey.create("TabGroups.selectedGroup");

    /** Tree path of the selected group node, from the root down to the group; absent when a tab is selected. */
    public static final DataKey<List<TabTreeNode>> SELECTED_GROUP_PATH = DataKey.create("TabGroups.selectedGroupPath");

    /** The selected tab; absent when a group (or nothing) is selected. */
    public static final DataKey<TabEntry> SELECTED_TAB = DataKey.create("TabGroups.selectedTab");

    /** The tabs of the selected tab's group in tree order (direct siblings, without subgroups), including itself. */
    public static final DataKey<List<TabEntry>> SELECTED_TAB_SIBLINGS = DataKey.create("TabGroups.selectedTabSiblings");

    private TabGroupsDataKeys() {
    }
}
