package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Decides when a pinned group is unpinned: once its last tab has been closed. Free of IDE types so that it can be
 * tested without a running platform.
 *
 * <p>It compares each new tree with the previous one. A pinned group that was there and is gone is unpinned only if
 * none of its files is open any more. A group that is gone while its files are still open (the grouping changed, a
 * module was renamed or briefly missing during a build tool sync, a file was moved) keeps its pin. So does a group
 * that never appeared, e.g. while the tabs are still being restored at startup.
 */
public final class PinCleanup {

    /** The files of every group with a pin key in the previous tree. */
    private Map<String, Set<Object>> lastFiles = Map.of();

    /**
     * Records the new tree and returns the pin keys among {@code pinnedGroups} whose groups lost their last tab since
     * the previous call.
     */
    public @NotNull Set<String> update(@NotNull TabTreeNode root, @NotNull Set<String> pinnedGroups) {
        Map<String, Set<Object>> files = new HashMap<>();
        collect(root, files);
        Set<Object> openFiles = new HashSet<>();
        for (TabEntry entry : root.getEntries()) openFiles.add(entry.file());

        Set<String> emptied = new HashSet<>();
        for (Map.Entry<String, Set<Object>> group : lastFiles.entrySet()) {
            String pinKey = group.getKey();
            if (!pinnedGroups.contains(pinKey) || files.containsKey(pinKey)) continue;
            if (group.getValue().stream().noneMatch(openFiles::contains)) emptied.add(pinKey);
        }
        lastFiles = files;
        return emptied;
    }

    private static void collect(TabTreeNode node, Map<String, Set<Object>> files) {
        if (node.getPinKey() != null) {
            Set<Object> groupFiles = files.computeIfAbsent(node.getPinKey(), key -> new HashSet<>());
            for (TabEntry entry : node.getEntries()) groupFiles.add(entry.file());
        }
        for (TabTreeNode child : node.getChildren()) collect(child, files);
    }
}
