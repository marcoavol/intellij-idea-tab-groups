package ch.marcoavol.tabgroups.tree;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import com.intellij.openapi.util.text.NaturalComparator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the grouped tree of open tabs: {@code Editor window → Module → Package/Directory → File}.
 * The window level exists only if more than one editor window has tabs (see {@link TabEntry#windowLabel()}); module
 * and directory levels only if their {@link GroupingRule} is enabled (like "Group By" in the Changes view). The
 * groups and the tabs are ordered after the plugin's order settings (see {@link GroupOrder} and {@link TabOrder}).
 * Files outside the modules are grouped like the top-level nodes of the Project view: "External Libraries" and
 * "Scratches and Consoles" (see {@link TabEntry#area()}); what the Project view does not show goes to
 * "&lt;no module&gt;". Unless the groups are in their custom order, the project's groups come first on every level,
 * as in the Project view, then those of these areas, and those of no module last; tabs are not ranked by area.
 *
 * <p>Packages and directories are nested ({@code com › example}), unless {@link GroupingRule#FLATTEN} is on; levels
 * without tabs of their own are then compacted into their only subgroup ({@code com.example}), like
 * <i>Compact Middle Packages</i> in the Project view. Pinned groups are never compacted away.
 */
public final class TabTreeBuilder {

    /** Label of the group for files that belong to no module. */
    public static final String NO_MODULE = "<no module>";

    /**
     * Groups before tabs (with {@link TabOrder#belowGroups()}, otherwise after them), pinned groups (with
     * {@link GroupOrder#pinnedFirst()}) and pinned tabs (with {@link TabOrder#pinnedFirst()}) first. Then groups as in
     * the Project view, the project's groups first (see {@link #rank}), or in their custom order, and tabs after
     * {@link TabOrder#sorting()}; in the custom order, tabs keep the order in which they were passed in (the sort is
     * stable).
     */
    private static Comparator<TabTreeNode> order(TabOrder tabOrder, GroupOrder groupOrder) {
        Comparator<TabTreeNode> byName = Comparator.comparing(TabTreeNode::getLabel, NaturalComparator.INSTANCE)
                .thenComparing(TabTreeNode::getLabel);                                // "File2" before "File10"
        Comparator<TabTreeNode> byRank = Comparator.comparingInt(TabTreeBuilder::rank);
        Comparator<TabTreeNode> groups = switch (groupOrder.sorting()) {
            case NAME, TYPE -> byRank.thenComparing(byName);
            case NEWEST_FIRST -> byRank.thenComparing(Comparator.comparingLong(TabTreeBuilder::modified).reversed())
                    .thenComparing(byName);
            case OLDEST_FIRST -> byRank.thenComparingLong(TabTreeBuilder::modified).thenComparing(byName);
            case CUSTOM -> Comparator.comparingInt(groupOrder::customPlace).thenComparing(byRank).thenComparing(byName);
        };
        Comparator<TabEntry> tabSort = tabOrder.comparator();
        Comparator<TabTreeNode> tabs = tabSort != null
                ? Comparator.comparing(TabTreeNode::getEntry, tabSort) : (a, b) -> 0;
        return Comparator
                .comparing((TabTreeNode node) -> (node.getKind() == TabTreeNode.Kind.FILE) == tabOrder.belowGroups())
                .thenComparing((TabTreeNode node) -> !comesFirst(node, tabOrder, groupOrder))
                .thenComparing((a, b) -> (a.getKind() == TabTreeNode.Kind.FILE ? tabs : groups).compare(a, b));
    }

    /** The modification time of a group: that of its tab changed last. */
    private static long modified(TabTreeNode group) {
        return group.getEntries().stream().mapToLong(TabEntry::modified).max().orElse(0);
    }

    private static boolean comesFirst(TabTreeNode node, TabOrder tabOrder, GroupOrder groupOrder) {
        return node.isPinnedTabOrGroup()
                && (node.getKind() == TabTreeNode.Kind.FILE ? tabOrder.pinnedFirst() : groupOrder.pinnedFirst());
    }

    private TabTreeBuilder() {
    }

    /**
     * The place of a group as in the Project view: 0 for groups of the project's modules (or mixed groups), 1 for
     * groups of an area such as "External Libraries", 2 for groups of no module.
     */
    private static int rank(TabTreeNode node) {
        if (areaOf(node) != null) return 1;
        List<TabEntry> entries = node.getEntries();
        boolean noModule = !entries.isEmpty()
                && entries.stream().allMatch(entry -> entry.area() == null && entry.module() == null);
        return noModule ? 2 : 0;
    }

    /** The area (e.g. "External Libraries") that all tabs of a group or the tab belong to, or {@code null}. */
    public static @Nullable Area areaOf(@NotNull TabTreeNode node) {
        List<TabEntry> entries = node.getEntries();
        if (entries.isEmpty()) return null;
        Area area = entries.get(0).area();
        return area != null && entries.stream().allMatch(entry -> area == entry.area()) ? area : null;
    }

    public static @NotNull TabTreeNode build(@NotNull List<TabEntry> entries, @NotNull Set<GroupingRule> rules) {
        return build(entries, rules, Set.of());
    }

    public static @NotNull TabTreeNode build(@NotNull List<TabEntry> entries, @NotNull Set<GroupingRule> rules,
                                             @NotNull Set<String> pinnedGroups) {
        return build(entries, rules, pinnedGroups, TabOrder.DEFAULT);
    }

    public static @NotNull TabTreeNode build(@NotNull List<TabEntry> entries, @NotNull Set<GroupingRule> rules,
                                             @NotNull Set<String> pinnedGroups, @NotNull TabOrder tabOrder) {
        return build(entries, rules, pinnedGroups, tabOrder, GroupOrder.DEFAULT);
    }

    /**
     * @param entries      the tabs in the order of the tab bar, window by window
     * @param pinnedGroups pin keys (see {@link TabTreeNode#getPinKey()}) of the module and directory groups that are pinned
     * @param tabOrder     how the tabs are ordered within their group
     * @param groupOrder   how the groups are ordered among their siblings
     */
    public static @NotNull TabTreeNode build(@NotNull List<TabEntry> entries, @NotNull Set<GroupingRule> rules,
                                             @NotNull Set<String> pinnedGroups, @NotNull TabOrder tabOrder,
                                             @NotNull GroupOrder groupOrder) {
        boolean byModule = rules.contains(GroupingRule.MODULE);
        boolean byDirectory = rules.contains(GroupingRule.PACKAGE);
        boolean flatten = rules.contains(GroupingRule.FLATTEN);

        TabTreeNode root = TabTreeNode.root();
        Map<String, TabTreeNode> groups = new LinkedHashMap<>();

        for (TabEntry entry : entries) {
            TabTreeNode parent = root;
            String window = "";
            String pinKey = "";
            if (entry.windowLabel() != null) {
                window = "w:" + entry.windowKey();
                parent = groups.computeIfAbsent(window,
                        k -> addChild(root, TabTreeNode.window(entry.windowLabel(), entry.windowKey())));
            }
            // Areas get their own keys, so their groups never merge with a module or package of the project.
            Area area = entry.area();
            if (byModule) {
                String module = area != null ? area.label() : entry.module() != null ? entry.module() : NO_MODULE;
                pinKey = area != null ? areaKey(pinKey, area) : moduleKey(pinKey, module);
                parent = groupFor(groups, window + pinKey, parent, TabTreeNode.Kind.MODULE, module, pinKey, pinnedGroups);
            }
            if (byDirectory && !entry.directory().isEmpty()) {
                if (area != null && !byModule) pinKey = areaKey(pinKey, area);
                // A group's key holds its whole path (not one level per group), so a group keeps its pin and
                // collapsed state when "Flatten View" is switched or when it is compacted.
                String directory = entry.directory();
                List<String> levels = flatten ? List.of(directory) : levels(directory, entry.directorySeparator());
                StringBuilder path = new StringBuilder();
                for (String level : levels) {
                    if (!path.isEmpty()) path.append(entry.directorySeparator());
                    path.append(level);
                    String levelKey = directoryKey(pinKey, path.toString());
                    parent = groupFor(groups, window + levelKey, parent, TabTreeNode.Kind.DIRECTORY, level, levelKey,
                            pinnedGroups);
                }
            }
            parent.mutableChildren().add(TabTreeNode.file(entry));
        }

        if (!flatten) compact(root);
        sort(root, order(tabOrder, groupOrder));
        return root;
    }

    // Pin keys (see TabTreeNode#getPinKey) are stored in the workspace file, so their format must not change:
    // "|m:<module>" or "|a:<area>", followed by "|d:<directory path>" for directory groups.

    private static String moduleKey(String parentKey, String module) {
        return parentKey + "|m:" + module;
    }

    private static String areaKey(String parentKey, Area area) {
        return parentKey + "|a:" + area.label();
    }

    private static String directoryKey(String parentKey, String path) {
        return parentKey + "|d:" + path;
    }

    /** The levels of a package or directory path, e.g. {@code [com, example]}; a leading separator stays on the first. */
    static List<String> levels(String directory, char separator) {
        List<String> levels = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= directory.length(); i++) {
            if (i == directory.length() || directory.charAt(i) == separator) {
                if (i > start) levels.add(directory.substring(start, i));
                start = i + 1;
            }
        }
        if (levels.isEmpty()) levels.add(directory);
        return levels;
    }

    /**
     * Merges each directory group that has no tabs of its own and exactly one subgroup into that subgroup, keeping
     * the subgroup's key and pin; a pinned group stays as it is.
     */
    private static void compact(TabTreeNode node) {
        List<TabTreeNode> children = node.mutableChildren();
        for (int i = 0; i < children.size(); i++) {
            TabTreeNode child = children.get(i);
            while (child.getKind() == TabTreeNode.Kind.DIRECTORY && !child.isPinned()
                    && child.getChildren().size() == 1
                    && child.getChildren().get(0).getKind() == TabTreeNode.Kind.DIRECTORY) {
                TabTreeNode only = child.getChildren().get(0);
                char separator = only.getEntries().get(0).directorySeparator();
                TabTreeNode merged = TabTreeNode.group(TabTreeNode.Kind.DIRECTORY,
                        child.getLabel() + separator + only.getLabel(), only.getPinKey(), only.isPinned());
                merged.mutableChildren().addAll(only.getChildren());
                child = merged;
            }
            children.set(i, child);
            compact(child);
        }
    }

    private static TabTreeNode groupFor(Map<String, TabTreeNode> groups, String key, TabTreeNode parent,
                                        TabTreeNode.Kind kind, String label, String pinKey, Set<String> pinnedGroups) {
        return groups.computeIfAbsent(key, k -> addChild(parent,
                TabTreeNode.group(kind, label, pinKey, pinKey != null && pinnedGroups.contains(pinKey))));
    }

    private static TabTreeNode addChild(TabTreeNode parent, TabTreeNode child) {
        parent.mutableChildren().add(child);
        return child;
    }

    /**
     * Windows keep the order in which they were passed in, so they are not re-sorted: the IDE's order, in which the
     * windows were created (also for "Next Splitter"), not their place on the screen.
     */
    private static void sort(TabTreeNode node, Comparator<TabTreeNode> order) {
        if (node.getKind() != TabTreeNode.Kind.ROOT || node.getChildren().stream().noneMatch(
                child -> child.getKind() == TabTreeNode.Kind.WINDOW)) {
            node.mutableChildren().sort(order);
        }
        for (TabTreeNode child : node.mutableChildren()) sort(child, order);
    }
}
