package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.GroupClosing;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import junit.framework.TestCase;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class TestGroupClosing extends TestCase {

    // Module "app" with the directories "a", "b", "c" (in this order) and a file directly in the module.
    private static final TabEntry A1 = tab("A1", "app", "a", false);
    private static final TabEntry A2 = tab("A2", "app", "a", true);
    private static final TabEntry B1 = tab("B1", "app", "b", false);
    private static final TabEntry C1 = tab("C1", "app", "c", false);
    private static final TabEntry C2 = tab("C2", "app", "c", true);
    private static final TabEntry ROOT_FILE = tab("Root", "app", "", false);
    private static final TabEntry LIB = tab("Lib", "lib", "x", false);

    private static final TabTreeNode ROOT = TabTreeBuilder.build(
            List.of(A1, A2, B1, C1, C2, ROOT_FILE, LIB), EnumSet.allOf(GroupingRule.class));

    public void testGroupClosesItsUnpinnedTabs() {
        assertEquals(Set.of(A1, B1, C1, ROOT_FILE), Set.copyOf(GroupClosing.group(last(path("app")))));
        assertEquals(List.of(A1), GroupClosing.group(last(path("app", "a"))));
    }

    public void testSiblingTabsAboveAndBelowSkipPinnedTabs() {
        TabEntry pinned = tab("P", "app", "", true);
        TabEntry first = tab("F", "app", "", false);
        TabEntry middle = tab("M", "app", "", false);
        TabEntry end = tab("Z", "app", "", false);
        List<TabEntry> siblings = List.of(pinned, first, middle, end);
        assertEquals(List.of(first), GroupClosing.siblingTabs(siblings, middle, true));
        assertEquals(List.of(end), GroupClosing.siblingTabs(siblings, middle, false));
        assertEquals(List.of(), GroupClosing.siblingTabs(siblings, first, true));
        assertNull(GroupClosing.siblingTabs(siblings, A1, true));
    }

    public void testOthersClosesUnpinnedTabsOutsideTheGroup() {
        assertEquals(Set.of(A1, C1, ROOT_FILE, LIB), Set.copyOf(GroupClosing.others(path("app", "b"))));
        assertEquals(List.of(LIB), GroupClosing.others(path("app")));
    }

    public void testAllClosesEveryUnpinnedTab() {
        assertEquals(Set.of(A1, B1, C1, ROOT_FILE, LIB), Set.copyOf(GroupClosing.all(path("app", "b"))));
    }

    public void testUnmodifiedKeepsModifiedAndPinnedTabs() {
        assertEquals(List.of(A1), GroupClosing.unmodified(path("app", "a"), tab -> false));
        assertEquals(List.of(), GroupClosing.unmodified(path("app", "a"), tab -> tab == A1));
    }

    public void testGroupsAboveAndBelowOnlyTouchSiblingGroups() {
        assertEquals(List.of(A1), GroupClosing.siblingGroups(path("app", "b"), true));
        assertEquals(List.of(C1), GroupClosing.siblingGroups(path("app", "b"), false));
        assertEquals(List.of(), GroupClosing.siblingGroups(path("app", "a"), true));
        assertEquals(List.of(B1, C1), GroupClosing.siblingGroups(path("app", "a"), false));
        assertEquals(List.of(LIB), GroupClosing.siblingGroups(path("app"), false));
    }

    public void testOthersAndAllStayInTheGroupsEditorWindow() {
        TabEntry left = new TabEntry("l", "w1", "Editor 1", "Left", "app", "a", false, false);
        TabEntry leftOther = new TabEntry("lo", "w1", "Editor 1", "LeftOther", "app", "b", false, false);
        TabEntry right = new TabEntry("r", "w2", "Editor 2", "Right", "app", "b", false, false);
        TabTreeNode root = TabTreeBuilder.build(List.of(left, leftOther, right), EnumSet.of(GroupingRule.PACKAGE));
        TabTreeNode window = root.getChildren().get(0);
        List<TabTreeNode> groupA = List.of(root, window, window.getChildren().get(0));

        assertEquals(List.of(leftOther), GroupClosing.others(groupA));
        assertEquals(List.of(left, leftOther), GroupClosing.all(groupA));
        assertEquals(List.of(), GroupClosing.others(List.of(root, window)));
    }

    // The same tabs with the directory "c" and the module "lib" pinned as groups.
    private static final TabTreeNode PINNED_ROOT = TabTreeBuilder.build(
            List.of(A1, A2, B1, C1, C2, ROOT_FILE, LIB), EnumSet.allOf(GroupingRule.class),
            Set.of("|m:app|d:c", "|m:lib"));

    public void testOthersAndAllSkipPinnedGroups() {
        assertEquals(Set.of(A1, ROOT_FILE), Set.copyOf(GroupClosing.others(pathIn(PINNED_ROOT, "app", "b"))));
        assertEquals(Set.of(A1, B1, ROOT_FILE), Set.copyOf(GroupClosing.all(pathIn(PINNED_ROOT, "app", "b"))));
        // "All" skips the selected group too when it is pinned, like "Close All Tabs" keeps pinned tabs.
        assertEquals(Set.of(A1, B1, ROOT_FILE), Set.copyOf(GroupClosing.all(pathIn(PINNED_ROOT, "app", "c"))));
    }

    public void testGroupsAboveAndBelowSkipPinnedGroups() {
        // The pinned "c" comes first among the directories of "app".
        assertEquals(List.of(), GroupClosing.siblingGroups(pathIn(PINNED_ROOT, "app", "a"), true));
        assertEquals(List.of(B1), GroupClosing.siblingGroups(pathIn(PINNED_ROOT, "app", "a"), false));
        assertEquals(List.of(A1), GroupClosing.siblingGroups(pathIn(PINNED_ROOT, "app", "b"), true));
        // The pinned "lib" comes before "app"; below it, "app" closes without its pinned subgroup "c".
        assertEquals(Set.of(A1, B1, ROOT_FILE), Set.copyOf(GroupClosing.siblingGroups(pathIn(PINNED_ROOT, "lib"), false)));
        assertEquals(List.of(), GroupClosing.siblingGroups(pathIn(PINNED_ROOT, "app"), true));
    }

    public void testUnmodifiedActsOnAPinnedGroupItselfButSkipsPinnedSubgroups() {
        assertEquals(List.of(C1), GroupClosing.unmodified(pathIn(PINNED_ROOT, "app", "c"), tab -> false));
        assertEquals(Set.of(A1, B1, ROOT_FILE),
                Set.copyOf(GroupClosing.unmodified(pathIn(PINNED_ROOT, "app"), tab -> false)));
    }

    private static List<TabTreeNode> path(String... labels) {
        return pathIn(ROOT, labels);
    }

    private static List<TabTreeNode> pathIn(TabTreeNode root, String... labels) {
        List<TabTreeNode> path = new ArrayList<>(List.of(root));
        TabTreeNode node = root;
        for (String label : labels) {
            node = node.getChildren().stream().filter(child -> child.getLabel().equals(label)).findFirst().orElseThrow();
            path.add(node);
        }
        return path;
    }

    private static TabTreeNode last(List<TabTreeNode> path) {
        return path.get(path.size() - 1);
    }

    private static TabEntry tab(String name, String module, String directory, boolean pinned) {
        return new TabEntry(name, null, null, name, module, directory, false, pinned);
    }
}
