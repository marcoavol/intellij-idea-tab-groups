package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.Sorting;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabOrder;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import junit.framework.TestCase;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class TestTabDrop extends TestCase {

    private static final TabDrop.Rules FREE = new TabDrop.Rules(true, true, true, entry -> false);
    private static final TabOrder TAB_BAR_ORDER = new TabOrder(Sorting.CUSTOM, true, true);

    private static final List<TabEntry> FLAT = List.of(
            new TabEntry("a", "w", null, "A.java", "app", "com", false, false),
            new TabEntry("b", "w", null, "B.java", "app", "com", false, false),
            new TabEntry("c", "w", null, "C.java", "app", "org", false, false),
            new TabEntry("d", "w", null, "D.java", "app", "com", false, false));

    private static TabTreeNode build(List<TabEntry> tabs, Set<GroupingRule> rules) {
        return TabTreeBuilder.build(tabs, rules, Set.of(), TAB_BAR_ORDER);
    }

    /** The nodes from the root down to the node with the given label. */
    private static List<TabTreeNode> path(TabTreeNode root, String label) {
        List<TabTreeNode> path = new ArrayList<>();
        path.add(root);
        return find(root, label, path) ? path : List.of();
    }

    private static boolean find(TabTreeNode node, String label, List<TabTreeNode> path) {
        for (TabTreeNode child : node.getChildren()) {
            path.add(child);
            if (child.getLabel().equals(label) || find(child, label, path)) return true;
            path.remove(path.size() - 1);
        }
        return false;
    }

    private static TabDrop drop(TabTreeNode root, String dragged, String over, boolean below, TabDrop.Rules rules) {
        return TabDrop.of(path(root, dragged), path(root, over), below, rules);
    }

    public void testTabIsSortedBeforeOrAfterAnotherTab() {
        TabTreeNode root = build(FLAT, EnumSet.noneOf(GroupingRule.class));
        assertEquals(new TabDrop.Sort(FLAT.get(0), FLAT.get(2), true), drop(root, "A.java", "C.java", true, FREE));
        assertEquals(new TabDrop.Sort(FLAT.get(3), FLAT.get(0), false), drop(root, "D.java", "A.java", false, FREE));
    }

    public void testDropThatKeepsThePlaceDoesNothing() {
        TabTreeNode root = build(FLAT, EnumSet.noneOf(GroupingRule.class));
        assertNull(drop(root, "A.java", "A.java", true, FREE));
        assertNull("above the next tab", drop(root, "A.java", "B.java", false, FREE));
        assertNull("below the previous tab", drop(root, "B.java", "A.java", true, FREE));
    }

    public void testTabIsSortedOnlyWithinItsGroup() {
        TabTreeNode root = build(FLAT, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals(new TabDrop.Sort(FLAT.get(3), FLAT.get(0), false), drop(root, "D.java", "A.java", false, FREE));
        assertNull("other group", drop(root, "A.java", "C.java", true, FREE));
        assertNull("group row", drop(root, "A.java", "org", true, FREE));
    }

    public void testGroupIsSortedBeforeOrAfterASiblingGroup() {
        TabTreeNode root = build(FLAT, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals(new TabDrop.SortGroup("|d:com", "|d:org", true), drop(root, "com", "org", true, FREE));
        assertEquals(new TabDrop.SortGroup("|d:org", "|d:com", false), drop(root, "org", "com", false, FREE));
        assertNull("keeps its place", drop(root, "com", "org", false, FREE));
        assertNull("onto a tab", drop(root, "com", "A.java", true, FREE));
        assertNull("a tab onto a group", drop(root, "A.java", "com", true, FREE));
    }

    public void testGroupIsSortedOnlyAmongTheGroupsOfItsParent() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", "w", null, "A.java", "app", "a", false, false),
                new TabEntry("b", "w", null, "B.java", "app", "b", false, false),
                new TabEntry("c", "w", null, "C.java", "lib", "c", false, false));
        TabTreeNode root = build(tabs, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE));
        assertEquals(new TabDrop.SortGroup("|m:app|d:a", "|m:app|d:b", true), drop(root, "a", "b", true, FREE));
        assertNull("other parent", drop(root, "a", "c", true, FREE));
        assertNull("other level", drop(root, "a", "lib", true, FREE));
        assertEquals(new TabDrop.SortGroup("|m:lib", "|m:app", false), drop(root, "lib", "app", false, FREE));
    }

    public void testWithPinnedGroupsFirstGroupsStayOnTheirSideOfThePin() {
        TabTreeNode root = TabTreeBuilder.build(FLAT, EnumSet.of(GroupingRule.PACKAGE), Set.of("|d:org"),
                TAB_BAR_ORDER);
        assertNull(drop(root, "com", "org", false, FREE));
        TabDrop.Rules pinnedGroupsAnywhere = new TabDrop.Rules(true, true, false, entry -> false);
        assertEquals(new TabDrop.SortGroup("|d:com", "|d:org", false),
                drop(root, "com", "org", false, pinnedGroupsAnywhere));
    }

    public void testWithPinnedTabsFirstTabsStayOnTheirSideOfThePin() {
        List<TabEntry> tabs = List.of(
                new TabEntry("p", "w", null, "P.java", "app", "", false, true),
                new TabEntry("a", "w", null, "A.java", "app", "", false, false),
                new TabEntry("b", "w", null, "B.java", "app", "", false, false));
        TabTreeNode root = build(tabs, EnumSet.noneOf(GroupingRule.class));
        assertNull(drop(root, "B.java", "P.java", false, FREE));
        assertEquals(new TabDrop.Sort(tabs.get(2), tabs.get(0), false),
                drop(root, "B.java", "P.java", false, new TabDrop.Rules(true, false, true, entry -> false)));
    }

    public void testNothingIsSortedWhileTheIdeKeepsTabsSorted() {
        TabTreeNode root = build(FLAT, EnumSet.noneOf(GroupingRule.class));
        assertNull(drop(root, "A.java", "C.java", true, new TabDrop.Rules(false, true, true, entry -> false)));
    }

    /** Tabs in two editor windows, "Editor 1" and "Editor 2" ("Window 2" is detached, see {@link #DETACHED}). */
    private static final List<TabEntry> WINDOWS = List.of(
            new TabEntry("a", "w1", "Editor 1", "A.java", "app", "com", false, false),
            new TabEntry("b", "w1", "Editor 1", "B.java", "app", "org", false, false),
            new TabEntry("c", "w2", "Editor 2", "C.java", "app", "com", false, false),
            new TabEntry("d", "w3", "Window 2", "D.java", "app", "com", false, false));

    private static final TabDrop.Rules DETACHED = new TabDrop.Rules(true, true, true, entry -> entry.window().equals("w3"));

    public void testTabOrGroupIsMovedOntoAnyRowOfAnotherEditorWindow() {
        TabTreeNode root = build(WINDOWS, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals(new TabDrop.MoveToWindow(List.of(WINDOWS.get(0)), "w2"),
                drop(root, "A.java", "Editor 2", false, DETACHED));
        assertEquals("whole group", new TabDrop.MoveToWindow(List.of(WINDOWS.get(1)), "w2"),
                drop(root, "org", "Editor 2", true, DETACHED));
        assertEquals("out of a detached window", new TabDrop.MoveToWindow(List.of(WINDOWS.get(3)), "w1"),
                drop(root, "D.java", "Editor 1", false, DETACHED));
        assertEquals("onto a tab of the window", new TabDrop.MoveToWindow(List.of(WINDOWS.get(0)), "w2"),
                drop(root, "A.java", "C.java", true, DETACHED));
        assertEquals("onto a group of the window", new TabDrop.MoveToWindow(List.of(WINDOWS.get(3)), "w1"),
                drop(root, "D.java", "org", false, DETACHED));
    }

    public void testTabsAreMovedOnlyToAnotherMainWindowEditor() {
        TabTreeNode root = build(WINDOWS, EnumSet.of(GroupingRule.PACKAGE));
        assertNull("own window", drop(root, "A.java", "Editor 1", false, DETACHED));
        assertNull("own window's group", drop(root, "A.java", "org", false, DETACHED));
        assertNull("detached window", drop(root, "A.java", "Window 2", false, DETACHED));
        assertNull("tab of a detached window", drop(root, "A.java", "D.java", false, DETACHED));
    }

    /** Dropping an editor window on another one moves all its tabs there, so that its split closes. */
    public void testEditorWindowIsMovedOntoAnotherOne() {
        TabTreeNode root = build(WINDOWS, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals(new TabDrop.MoveToWindow(List.of(WINDOWS.get(0), WINDOWS.get(1)), "w2"),
                drop(root, "Editor 1", "Editor 2", false, DETACHED));
        assertEquals("out of a detached window, onto a tab", new TabDrop.MoveToWindow(List.of(WINDOWS.get(3)), "w1"),
                drop(root, "Window 2", "B.java", true, DETACHED));
        assertNull("own window", drop(root, "Editor 1", "A.java", false, DETACHED));
        assertNull("detached window", drop(root, "Editor 1", "Window 2", false, DETACHED));
    }

    /** The paths of all rows, as in a fully expanded tree. */
    private static List<List<TabTreeNode>> rows(TabTreeNode root) {
        List<List<TabTreeNode>> rows = new ArrayList<>();
        addRows(List.of(root), rows);
        return rows;
    }

    private static void addRows(List<TabTreeNode> path, List<List<TabTreeNode>> rows) {
        for (TabTreeNode child : path.get(path.size() - 1).getChildren()) {
            List<TabTreeNode> childPath = new ArrayList<>(path);
            childPath.add(child);
            rows.add(childPath);
            addRows(childPath, rows);
        }
    }

    private static TabDrop.Blocked blocked(TabTreeNode root, String dragged, TabDrop.Rules rules) {
        return TabDrop.blocked(path(root, dragged), rows(root), rules);
    }

    public void testRowThatCanBeDroppedSomewhereIsNotBlocked() {
        TabTreeNode root = build(FLAT, EnumSet.of(GroupingRule.PACKAGE));
        assertNull(blocked(root, "A.java", FREE));
        assertNull(blocked(root, "com", FREE));
    }

    public void testRowWithoutPlaceToGoIsBlocked() {
        TabTreeNode root = build(FLAT, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals("only tab of its group", TabDrop.Blocked.NO_PLACE, blocked(root, "C.java", FREE));
    }

    public void testOnlyPinnedGroupIsBlockedByPinnedGroupsFirst() {
        TabTreeNode root = TabTreeBuilder.build(FLAT, EnumSet.of(GroupingRule.PACKAGE), Set.of("|d:org"),
                TAB_BAR_ORDER);
        assertEquals(TabDrop.Blocked.PINNED_GROUPS_FIRST, blocked(root, "org", FREE));
        assertNull(blocked(root, "org", new TabDrop.Rules(true, true, false, entry -> false)));
        TabTreeNode bothPinned = TabTreeBuilder.build(FLAT, EnumSet.of(GroupingRule.PACKAGE),
                Set.of("|d:com", "|d:org"), TAB_BAR_ORDER);
        assertNull(blocked(bothPinned, "org", FREE));
    }

    public void testOnlyPinnedTabIsBlockedByPinnedTabsFirst() {
        List<TabEntry> tabs = List.of(
                new TabEntry("p", "w", null, "P.java", "app", "", false, true),
                new TabEntry("a", "w", null, "A.java", "app", "", false, false));
        TabTreeNode root = build(tabs, EnumSet.noneOf(GroupingRule.class));
        assertEquals(TabDrop.Blocked.PINNED_TABS_FIRST, blocked(root, "P.java", FREE));
    }

    public void testTabsAreBlockedWhileTheIdeKeepsThemSorted() {
        TabTreeNode root = build(FLAT, EnumSet.noneOf(GroupingRule.class));
        assertEquals(TabDrop.Blocked.SORTED_ALPHABETICALLY,
                blocked(root, "A.java", new TabDrop.Rules(false, true, true, entry -> false)));
    }

    public void testSortPutsTheFileNextToTheTarget() {
        TabDrop.Sort after = new TabDrop.Sort(FLAT.get(0), FLAT.get(2), true);
        assertEquals(List.of("b", "c", "a", "d"), after.apply(List.of("a", "b", "c", "d")));
        TabDrop.Sort before = new TabDrop.Sort(FLAT.get(3), FLAT.get(1), false);
        assertEquals(List.of("a", "d", "b", "c"), before.apply(List.of("a", "b", "c", "d")));
        assertEquals("a file that is gone changes nothing", List.of("b", "c"), after.apply(List.of("b", "c")));
    }

    public void testSortGroupPutsTheGroupNextToTheTarget() {
        TabDrop.SortGroup after = new TabDrop.SortGroup("|d:a", "|d:c", true);
        assertEquals(List.of("|d:b", "|d:c", "|d:a"), after.apply(List.of("|d:a", "|d:b", "|d:c")));
        TabDrop.SortGroup before = new TabDrop.SortGroup("|d:c", "|d:a", false);
        assertEquals(List.of("|d:c", "|d:a", "|d:b"), before.apply(List.of("|d:a", "|d:b", "|d:c")));
        assertEquals("a group that is gone changes nothing", List.of("|d:b"), after.apply(List.of("|d:b")));
    }
}
