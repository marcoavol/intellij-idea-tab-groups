package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.GroupClosing;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import org.jetbrains.annotations.NotNull;

/**
 * What clicks, keys and menus in the tree do with a tab or a group. Pinning and splitting send no event of their own,
 * so the commands that change the tabs refresh the tree afterwards.
 */
final class TabCommands {

    private final Runnable refresh;

    /** @param refresh refreshes the tree right away */
    TabCommands(@NotNull Runnable refresh) {
        this.refresh = refresh;
    }

    void refresh() {
        refresh.run();
    }

    /** Single click: show the tab and keep the focus in the tree. */
    void show(@NotNull TabEntry entry) {
        OpenTabs.select(entry, false);
    }

    /** Double click / Enter: open the tab for good (a preview tab becomes a regular one), optionally focusing the editor. */
    void open(@NotNull TabEntry entry, boolean focusEditor) {
        OpenTabs.keepOpen(entry);
        OpenTabs.select(entry, focusEditor);
        refresh.run();
    }

    void close(@NotNull TabEntry entry) {
        OpenTabs.close(entry);
        refresh.run();
    }

    /** Closes the unpinned tabs of a group, except those of pinned subgroups. */
    void closeGroup(@NotNull TabTreeNode group) {
        GroupClosing.group(group).forEach(OpenTabs::close);
        refresh.run();
    }

    void unpin(@NotNull TabEntry entry) {
        OpenTabs.setPinned(entry, false);
        refresh.run();
    }
}
