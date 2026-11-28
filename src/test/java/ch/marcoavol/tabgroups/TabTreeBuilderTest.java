package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import junit.framework.TestCase;

import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

public class TabTreeBuilderTest extends TestCase {

    private static final List<TabEntry> TABS = List.of(
            new TabEntry("1", "Zeta.java", "app", "com.example.ui", false),
            new TabEntry("2", "Alpha.java", "app", "com.example.ui", true),
            new TabEntry("3", "Main.kt", "app", "com.example", false),
            new TabEntry("4", "build.gradle.kts", "app", "", false),
            new TabEntry("5", "Util.py", "lib", "tools", false),
            new TabEntry("6", "notes.md", null, "docs", false));

    public void testNoRulesGivesFlatSortedList() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.noneOf(GroupingRule.class));
        assertEquals("[Alpha.java, build.gradle.kts, Main.kt, notes.md, Util.py, Zeta.java]", labels(root));
        assertTrue(root.getChildren().stream().allMatch(n -> n.getKind() == TabTreeNode.Kind.FILE));
    }

    public void testGroupByModule() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE));
        assertEquals("[app, lib, " + TabTreeBuilder.NO_MODULE + "]", labels(root));
        assertEquals("[Alpha.java, build.gradle.kts, Main.kt, Zeta.java]", labels(root.getChildren().get(0)));
        assertEquals(4, root.getChildren().get(0).getFileCount());
    }

    public void testGroupByDirectoryKeepsRootFilesUngrouped() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals("[com.example, com.example.ui, docs, tools, build.gradle.kts]", labels(root));
        assertEquals(TabTreeNode.Kind.DIRECTORY, root.getChildren().get(0).getKind());
        assertEquals("[Alpha.java, Zeta.java]", labels(root.getChildren().get(1)));
    }

    public void testGroupByModuleAndDirectory() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.allOf(GroupingRule.class));
        TabTreeNode app = root.getChildren().get(0);
        assertEquals("app", app.getLabel());
        assertEquals("[com.example, com.example.ui, build.gradle.kts]", labels(app));
        assertEquals("[Main.kt]", labels(app.getChildren().get(0)));

        TabTreeNode noModule = root.getChildren().get(2);
        assertEquals("[docs]", labels(noModule));
        assertEquals("[notes.md]", labels(noModule.getChildren().get(0)));
    }

    public void testSameDirectoryInDifferentModulesIsSeparate() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", "A.java", "m1", "pkg", false),
                new TabEntry("b", "B.java", "m2", "pkg", false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.allOf(GroupingRule.class));
        assertEquals("[A.java]", labels(root.getChildren().get(0).getChildren().get(0)));
        assertEquals("[B.java]", labels(root.getChildren().get(1).getChildren().get(0)));
    }

    public void testPreviewFlagIsKept() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.noneOf(GroupingRule.class));
        TabEntry alpha = root.getChildren().get(0).getEntry();
        assertNotNull(alpha);
        assertTrue(alpha.preview());
    }

    private static String labels(TabTreeNode node) {
        return node.getChildren().stream().map(TabTreeNode::getLabel).collect(Collectors.joining(", ", "[", "]"));
    }
}
