package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.actionSystem.DataKey;

import java.util.List;

/** Data the Tab Groups tree provides to actions. */
public final class TabGroupsDataKeys {

    /** Tabs below the selected group node; absent when a single tab (or nothing) is selected. */
    public static final DataKey<List<TabEntry>> SELECTED_GROUP_TABS = DataKey.create("TabGroups.selectedGroupTabs");

    private TabGroupsDataKeys() {
    }
}
