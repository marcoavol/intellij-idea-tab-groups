package ch.marcoavol.tabgroups.tree;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the grouped tree of open tabs: {@code Module → Package/Directory → File}, where each level
 * is present only if its {@link GroupingRule} is enabled (like "Group By" in the Changes view).
 */
public final class TabTreeBuilder {

    /** Label of the group for files that belong to no module. */
    public static final String NO_MODULE = "<no module>";

    private static final Comparator<TabTreeNode> ORDER = Comparator
            .comparing((TabTreeNode node) -> node.getKind() == TabTreeNode.Kind.FILE)   // groups before files
            .thenComparing((TabTreeNode node) -> node.getLabel().equals(NO_MODULE))      // "<no module>" last
            .thenComparing(TabTreeNode::getLabel, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(TabTreeNode::getLabel);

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
            if (byModule) {
                String module = entry.module() != null ? entry.module() : NO_MODULE;
                key = "m:" + module;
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
        node.mutableChildren().sort(ORDER);
        for (TabTreeNode child : node.mutableChildren()) sort(child);
    }
}
