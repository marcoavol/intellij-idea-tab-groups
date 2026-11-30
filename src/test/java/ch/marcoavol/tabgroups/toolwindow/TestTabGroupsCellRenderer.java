package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.testFramework.LightVirtualFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.treeStructure.Tree;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.EnumSet;
import java.util.List;

/**
 * Rows are at most as wide as the visible part of the tree, so the × stays reachable for long names.
 * Module names are bold, package names are not.
 */
public class TestTabGroupsCellRenderer extends BasePlatformTestCase {

    private static final String LONG_NAME = "a-module-with-a-name-much-longer-than-the-tool-window-is-wide-".repeat(4);
    private static final String SHORT_NAME = "app";
    private static final String LONG_PACKAGE = "com.example." + "a-package-with-a-long-name.".repeat(10) + "settings";
    private static final String LONG_FILE_NAME = "AFileWithANameMuchLongerThanTheToolWindowIsWide".repeat(4) + ".java";

    private Tree tree;
    private TabGroupsCellRenderer renderer;
    private JScrollPane scrollPane;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "Main.java", LONG_NAME, "com.example", false, false),
                new TabEntry("2", null, null, "Util.java", SHORT_NAME, "com.example", false, false),
                new TabEntry(new LightVirtualFile(LONG_FILE_NAME, ""), null, null, LONG_FILE_NAME, SHORT_NAME, "com.example", false, false),
                new TabEntry("4", null, null, "Settings.java", SHORT_NAME, LONG_PACKAGE, false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE, GroupingRule.FLATTEN));
        tree = new Tree(new DefaultTreeModel(toSwing(root)));
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        renderer = new TabGroupsCellRenderer(getProject(), () -> false, file -> null);
        tree.setCellRenderer(renderer);
        // Expand all groups so that the package and file rows exist; rows added by an expansion come after it.
        for (int row = 0; row < tree.getRowCount(); row++) tree.expandRow(row);
        scrollPane = ScrollPaneFactory.createScrollPane(tree, true);
        scrollPane.setSize(300, 400);
        scrollPane.doLayout();
        scrollPane.getViewport().doLayout();
        // The layout measures the rows before the viewport has its width, so they are measured again now that it
        // has one, as TabGroupsPanel does when the viewport is resized.
        TabGroupsCellRenderer.measureRowsAgain(tree);
        renderer.measureIndent(tree);
    }

    private static DefaultMutableTreeNode toSwing(TabTreeNode node) {
        DefaultMutableTreeNode swingNode = new DefaultMutableTreeNode(node, !node.getChildren().isEmpty());
        for (TabTreeNode child : node.getChildren()) swingNode.add(toSwing(child));
        return swingNode;
    }

    private int row(String label) {
        for (int row = 0; row < tree.getRowCount(); row++) {
            Object value = tree.getPathForRow(row).getLastPathComponent();
            TabTreeNode node = TreeNodes.nodeOf(value);
            if (node != null && node.getLabel().equals(label)) return row;
        }
        throw new AssertionError("no row " + label);
    }

    private Component render(int row) {
        Object value = tree.getPathForRow(row).getLastPathComponent();
        return tree.getCellRenderer().getTreeCellRendererComponent(tree, value, false, true, false, row, false);
    }

    public void testLongRowEndsAtTheRightEdgeOfTheVisibleTree() {
        int visibleWidth = scrollPane.getViewport().getWidth();
        assertTrue("viewport not laid out", visibleWidth > 0);
        int row = row(LONG_NAME);
        Rectangle bounds = tree.getRowBounds(row);
        Component rendered = render(row);
        SimpleColoredComponent text = coloredText(rendered);
        assertTrue("row ends at " + (bounds.x + bounds.width) + " (x " + bounds.x + ", width " + bounds.width
                        + "), visible width " + visibleWidth + "; rendered again: row width "
                        + rendered.getPreferredSize().width + ", text width "
                        + (text != null ? text.getPreferredSize().width : -1) + ", max row width "
                        + renderer.maxWidth(tree, tree.getPathForRow(row).getLastPathComponent()),
                bounds.x + bounds.width <= visibleWidth);
    }

    /** The tree indents deeper levels by more than the child indents of BasicTreeUI, so long names there fit too. */
    public void testLongFileRowEndsAtTheRightEdgeOfTheVisibleTree() {
        int visibleWidth = scrollPane.getViewport().getWidth();
        Rectangle bounds = tree.getRowBounds(row(LONG_FILE_NAME));
        assertTrue("row ends at " + (bounds.x + bounds.width) + " (x " + bounds.x + "), visible width " + visibleWidth,
                bounds.x + bounds.width <= visibleWidth);
    }

    public void testLongNameIsShortenedAndInTheTooltip() {
        JComponent rendered = (JComponent) render(row(LONG_NAME));
        assertEquals(LONG_NAME, rendered.getToolTipText());
        assertTrue(text(rendered), text(rendered).startsWith("a-module-") && text(rendered).endsWith("…  1"));
    }

    public void testLongPackageLosesItsStart() {
        JComponent rendered = (JComponent) render(row(LONG_PACKAGE));
        assertEquals(LONG_PACKAGE, rendered.getToolTipText());
        assertTrue(text(rendered), text(rendered).startsWith("…") && text(rendered).endsWith(".settings  1"));
    }

    public void testShortNameIsKept() {
        JComponent rendered = (JComponent) render(row(SHORT_NAME));
        assertNull(rendered.getToolTipText());
        Rectangle bounds = tree.getRowBounds(row(SHORT_NAME));
        assertTrue(bounds.width < scrollPane.getViewport().getWidth());
    }

    /** The style of the group label (the first fragment; the second is the file count). */
    private int labelStyle(String label) {
        SimpleColoredComponent text = coloredText(render(row(label)));
        assertNotNull("no text component", text);
        SimpleColoredComponent.ColoredIterator fragments = text.iterator();
        fragments.next();
        return fragments.getTextAttributes().getStyle();
    }

    /** The text the row shows, with the file count. */
    private static String text(Component rendered) {
        SimpleColoredComponent text = coloredText(rendered);
        assertNotNull("no text component", text);
        return text.getCharSequence(false).toString();
    }

    private static SimpleColoredComponent coloredText(Component component) {
        if (component instanceof SimpleColoredComponent colored) return colored;
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                SimpleColoredComponent found = coloredText(child);
                if (found != null) return found;
            }
        }
        return null;
    }

    public void testModuleNameIsBold() {
        assertTrue((labelStyle(SHORT_NAME) & SimpleTextAttributes.STYLE_BOLD) != 0);
    }

    public void testPackageNameIsNotBold() {
        assertEquals(0, labelStyle("com.example") & SimpleTextAttributes.STYLE_BOLD);
    }
}
