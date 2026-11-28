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
 * {@link GroupingRule} is enabled (like "Group By" in the Changes view). Pinned groups come first among the groups
 * and pinned tabs first among the tabs of their parent.
 * Tabs from external libraries and SDKs form one module group, "External Libraries", as in the Project view. On every
 * level, groups and tabs from external libraries come last, after "&lt;no module&gt;".
 */
public final class TabTreeBuilder {

    /** Label of the group for files that belong to no module. */
    public static final String NO_MODULE = "<no module>";
    /** Label of the module group for files from external libraries and SDKs, as in the Project view. */
    public static final String EXTERNAL_LIBRARIES = "External Libraries";

    private static final Comparator<TabTreeNode> ORDER = Comparator
            .comparing((TabTreeNode node) -> node.getKind() == TabTreeNode.Kind.FILE)   // groups before files
            .thenComparing((TabTreeNode node) -> !node.isPinnedTabOrGroup())            // pinned groups / tabs first
            .thenComparingInt(TabTreeBuilder::rank)                                     // "<no module>", then external
            .thenComparing(TabTreeNode::getLabel, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(TabTreeNode::getLabel);

    private TabTreeBuilder() {
    }

    /** 0 for project groups and tabs, 1 for "&lt;no module&gt;", 2 for external groups and tabs. */
    private static int rank(TabTreeNode node) {
        if (isExternal(node)) return 2;
        return node.getKind() == TabTreeNode.Kind.MODULE && node.getLabel().equals(NO_MODULE) ? 1 : 0;
    }

    /** Whether a group or tab holds only tabs from external libraries or SDKs. */
    public static boolean isExternal(@NotNull TabTreeNode node) {
        List<TabEntry> entries = node.getEntries();
        return !entries.isEmpty() && entries.stream().allMatch(entry -> entry.library() != null);
    }

    public static @NotNull TabTreeNode build(@NotNull List<TabEntry> entries, @NotNull Set<GroupingRule> rules) {
        return build(entries, rules, Set.of());
    }

    /**
     * @param pinnedGroups pin keys (see {@link TabTreeNode#getPinKey()}) of the module and directory groups that are pinned
     */
    public static @NotNull TabTreeNode build(@NotNull List<TabEntry> entries, @NotNull Set<GroupingRule> rules,
                                             @NotNull Set<String> pinnedGroups) {
        boolean byModule = rules.contains(GroupingRule.MODULE);
        boolean byDirectory = rules.contains(GroupingRule.PACKAGE);

        TabTreeNode root = TabTreeNode.root();
        Map<String, TabTreeNode> groups = new LinkedHashMap<>();

        for (TabEntry entry : entries) {
            TabTreeNode parent = root;
            String window = "";
            String pinKey = "";
            if (entry.windowLabel() != null) {
                window = "w:" + entry.windowLabel();
                parent = groupFor(groups, window, parent, TabTreeNode.Kind.WINDOW, entry.windowLabel(), null, pinnedGroups);
            }
            // External groups get their own keys, so they never merge with a module or package of the project.
            boolean external = entry.library() != null;
            if (byModule) {
                String module = external ? EXTERNAL_LIBRARIES : entry.module() != null ? entry.module() : NO_MODULE;
                pinKey = pinKey + (external ? "|l:" : "|m:") + module;
                parent = groupFor(groups, window + pinKey, parent, TabTreeNode.Kind.MODULE, module, pinKey, pinnedGroups);
            }
            if (byDirectory && !entry.directory().isEmpty()) {
                pinKey = pinKey + (external ? "|x:" : "|d:") + entry.directory();
                parent = groupFor(groups, window + pinKey, parent, TabTreeNode.Kind.DIRECTORY, entry.directory(), pinKey,
                        pinnedGroups);
            }
            parent.mutableChildren().add(TabTreeNode.file(entry));
        }

        sort(root);
        return root;
    }

    private static TabTreeNode groupFor(Map<String, TabTreeNode> groups, String key, TabTreeNode parent,
                                        TabTreeNode.Kind kind, String label, String pinKey, Set<String> pinnedGroups) {
        return groups.computeIfAbsent(key, k -> {
            TabTreeNode group = TabTreeNode.group(kind, label, pinKey, pinKey != null && pinnedGroups.contains(pinKey));
            parent.mutableChildren().add(group);
            return group;
        });
    }

    /** Windows keep the order in which they were passed in (their on-screen order), so they are not re-sorted. */
    private static void sort(TabTreeNode node) {
        if (node.getKind() != TabTreeNode.Kind.ROOT || node.getChildren().stream().noneMatch(
                child -> child.getKind() == TabTreeNode.Kind.WINDOW)) {
            node.mutableChildren().sort(ORDER);
        }
        for (TabTreeNode child : node.mutableChildren()) sort(child);
    }
}
