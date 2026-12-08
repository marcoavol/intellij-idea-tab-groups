package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.NodeKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import junit.framework.TestCase;

import java.util.EnumSet;
import java.util.List;

public class TestNodeKeys extends TestCase {

    public void testGroupKeepsItsKeyWhenFlattenViewIsSwitched() {
        List<TabEntry> tabs = List.of(new TabEntry("1", null, null, "A.java", "app", "com.example", false, false),
                new TabEntry("2", null, null, "B.java", "app", "com", false, false));
        TabTreeNode nested = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE));
        TabTreeNode flat = TabTreeBuilder.build(tabs, EnumSet.allOf(GroupingRule.class));

        TabTreeNode nestedModule = nested.getChildren().get(0);
        TabTreeNode nestedExample = nestedModule.getChildren().get(0).getChildren().get(0);
        TabTreeNode flatModule = flat.getChildren().get(0);
        TabTreeNode flatExample = flatModule.getChildren().stream()
                .filter(node -> node.getLabel().equals("com.example")).findFirst().orElseThrow();

        assertEquals(NodeKeys.of(List.of(nested, nestedModule, nestedModule.getChildren().get(0), nestedExample)),
                NodeKeys.of(List.of(flat, flatModule, flatExample)));
    }

    public void testTabsWithTheSameNameInOneGroupHaveDifferentKeys() {
        TabEntry first = new TabEntry("/a/README.md", null, null, "README.md", "app", "", false, false);
        TabEntry second = new TabEntry("/b/README.md", null, null, "README.md", "app", "", false, false);
        TabTreeNode root = TabTreeBuilder.build(List.of(first, second), EnumSet.noneOf(GroupingRule.class));
        assertFalse(NodeKeys.of(List.of(root, root.getChildren().get(0)))
                .equals(NodeKeys.of(List.of(root, root.getChildren().get(1)))));
    }

    public void testSameGroupInDifferentEditorWindowsHasDifferentKeys() {
        List<TabEntry> tabs = List.of(new TabEntry("a", "w1", "Editor 1", "A.java", "app", "", false, false),
                new TabEntry("a", "w2", "Editor 2", "A.java", "app", "", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE));
        TabTreeNode window1 = root.getChildren().get(0);
        TabTreeNode window2 = root.getChildren().get(1);
        assertFalse(NodeKeys.of(List.of(root, window1, window1.getChildren().get(0)))
                .equals(NodeKeys.of(List.of(root, window2, window2.getChildren().get(0)))));
    }

    /** When "Editor 1" closes, "Editor 2" becomes "Editor 1"; it keeps its own state, not the closed window's. */
    public void testEditorWindowIsKeyedByItsWindowKeyNotItsLabel() {
        TabEntry before = new TabEntry("a", "w2", "Editor 2", "A.java", "app", "", false, false, null, '.', "2", "", 0);
        TabEntry after = new TabEntry("a", "w2", "Editor 1", "A.java", "app", "", false, false, null, '.', "2", "", 0);
        TabEntry closedWindow =
                new TabEntry("a", "w1", "Editor 1", "A.java", "app", "", false, false, null, '.', "1", "", 0);
        assertEquals(windowKey(before), windowKey(after));
        assertFalse(windowKey(closedWindow).equals(windowKey(after)));
    }

    private static String windowKey(TabEntry entry) {
        TabTreeNode root = TabTreeBuilder.build(List.of(entry), EnumSet.noneOf(GroupingRule.class));
        return NodeKeys.of(List.of(root, root.getChildren().get(0)));
    }
}
