package ch.marcoavol.tabgroups.tree;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the grouped tree of open tabs: {@code Editor window → Module → Package/Directory → File}.
 * The window level exists only with split editors; module and directory levels only if their
 * {@link GroupingRule} is enabled (like "Group By" in the Changes view). Pinned tabs come first in their group.
 */
public final class TabTreeBuilder {

    /** Label of the group for files that belong to no module. */
    public static final String NO_MODULE = "<no module>";

    private static final Comparator<TabTreeNode> ORDER = Comparator
            .comparing((TabTreeNode node) -> node.getKind() == TabTreeNode.Kind.FILE)   // groups before files
            .thenComparing((TabTreeNode node) -> !isPinned(node))                       // pinned tabs first
            .thenComparing((TabTreeNode node) -> node.getLabel().equals(NO_MODULE))      // "<no module>" last
            .thenComparing(TabTreeNode::getLabel, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(TabTreeNode::getLabel);

    /** Windows keep the order in which they were passed in (their on-screen order), so they are not re-sorted. */
    private static boolean isPinned(TabTreeNode node) {
        return node.getEntry() != null && node.getEntry().pinned();
    }

    private TabTreeBuilder() {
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
