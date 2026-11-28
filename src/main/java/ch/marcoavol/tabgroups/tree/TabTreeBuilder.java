package ch.marcoavol.tabgroups.tree;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the grouped tree of open tabs: {@code Editor window → Module → Package/Directory → File}.
 * The window level exists only with split editors; module and directory levels only if their
 * {@link GroupingRule} is enabled (like "Group By" in the Changes view). Pinned tabs come first in their group.
 * Groups of external libraries come after the project's modules, "&lt;no module&gt;" last.
 */
public final class TabTreeBuilder {

    /** Label of the group for files that belong to no module. */
    public static final String NO_MODULE = "<no module>";

    private static final Comparator<TabTreeNode> ORDER = Comparator
            .comparing((TabTreeNode node) -> node.getKind() == TabTreeNode.Kind.FILE)   // groups before files
            .thenComparing((TabTreeNode node) -> !isPinned(node))                       // pinned tabs first
            .thenComparingInt(TabTreeBuilder::moduleRank)                               // libraries, then "<no module>"
            .thenComparing(TabTreeNode::getLabel, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(TabTreeNode::getLabel);

    /** Windows keep the order in which they were passed in (their on-screen order), so they are not re-sorted. */
    private static boolean isPinned(TabTreeNode node) {
        return node.getEntry() != null && node.getEntry().pinned();
    }

    private TabTreeBuilder() {
    }

    /** 0 for project modules and other nodes, 1 for library groups, 2 for "&lt;no module&gt;". */
    private static int moduleRank(TabTreeNode node) {
        if (node.getKind() != TabTreeNode.Kind.MODULE) return 0;
        if (node.getLabel().equals(NO_MODULE)) return 2;
        return libraryOf(node) != null ? 1 : 0;
    }

    /**
     * The library or SDK of a module group whose tabs come from an external library (e.g. {@code < 18 >} for the
     * group {@code java.base}), or {@code null} for other nodes.
     */
    public static @Nullable String libraryOf(@NotNull TabTreeNode node) {
        if (node.getKind() != TabTreeNode.Kind.MODULE) return null;
        List<TabEntry> entries = node.getEntries();
        return entries.isEmpty() ? null : entries.get(0).library();
    }

    public static @NotNull TabTreeNode build(@NotNull List<TabEntry> entries, @NotNull Set<GroupingRule> rules) {
        boolean byModule = rules.contains(GroupingRule.MODULE);
        boolean byDirectory = rules.contains(GroupingRule.PACKAGE);

        TabTreeNode root = TabTreeNode.root();
        Map<String, TabTreeNode> groups = new LinkedHashMap<>();

        for (TabEntry entry : entries) {
            TabTreeNode parent = root;
            String key = "";
            if (entry.windowLabel() != null) {
                key = "w:" + entry.windowLabel();
                parent = groupFor(groups, key, parent, TabTreeNode.Kind.WINDOW, entry.windowLabel());
            }
            if (byModule) {
                String module = entry.module() != null ? entry.module() : NO_MODULE;
                key = key + "|m:" + module;
                parent = groupFor(groups, key, parent, TabTreeNode.Kind.MODULE, module);
            }
            if (byDirectory && !entry.directory().isEmpty()) {
                key = key + "|d:" + entry.directory();
                parent = groupFor(groups, key, parent, TabTreeNode.Kind.DIRECTORY, entry.directory());
            }
            parent.mutableChildren().add(TabTreeNode.file(entry));
        }

        sort(root);
        return root;
    }

    private static TabTreeNode groupFor(Map<String, TabTreeNode> groups, String key, TabTreeNode parent,
                                        TabTreeNode.Kind kind, String label) {
        return groups.computeIfAbsent(key, k -> {
            TabTreeNode group = TabTreeNode.group(kind, label);
            parent.mutableChildren().add(group);
            return group;
        });
    }

    private static void sort(TabTreeNode node) {
        if (node.getKind() != TabTreeNode.Kind.ROOT || node.getChildren().stream().noneMatch(
                child -> child.getKind() == TabTreeNode.Kind.WINDOW)) {
            node.mutableChildren().sort(ORDER);
        }
        for (TabTreeNode child : node.mutableChildren()) sort(child);
    }
}
