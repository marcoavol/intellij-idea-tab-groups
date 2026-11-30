package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.treeStructure.Tree;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.plaf.basic.BasicTreeUI;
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

    private Tree tree;
    private JScrollPane scrollPane;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "Main.java", LONG_NAME, "com.example", false, false),
                new TabEntry("2", null, null, "Util.java", SHORT_NAME, "com.example", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE, GroupingRule.FLATTEN));
        tree = new Tree(new DefaultTreeModel(toSwing(root)));
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setCellRenderer(new TabGroupsCellRenderer(getProject(), () -> false, file -> null));
        // Expand all groups so that the package and file rows exist; rows added by an expansion come after it.
        for (int row = 0; row < tree.getRowCount(); row++) tree.expandRow(row);
        scrollPane = ScrollPaneFactory.createScrollPane(tree, true);
        scrollPane.setSize(300, 400);
        scrollPane.doLayout();
        scrollPane.getViewport().doLayout();
        // The layout measures the rows before the viewport has its width, so they are measured again now that it
        // has one, as TabGroupsPanel does when the viewport is resized.
        if (tree.getUI() instanceof BasicTreeUI ui) ui.setLeftChildIndent(ui.getLeftChildIndent());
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

    /** The UI, its indents and each row's level and x, to compare with {@link TabGroupsCellRenderer#maxWidth}. */
    private String rowGeometry() {
        StringBuilder geometry = new StringBuilder(tree.getUI().getClass().getName());
        if (tree.getUI() instanceof BasicTreeUI ui) {
            geometry.append(" indents ").append(ui.getLeftChildIndent()).append('+').append(ui.getRightChildIndent());
        }
        geometry.append(" insets ").append(tree.getInsets()).append(" rows");
        for (int row = 0; row < tree.getRowCount(); row++) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) tree.getPathForRow(row).getLastPathComponent();
            geometry.append(" [level ").append(node.getLevel()).append(" x ").append(tree.getRowBounds(row).x).append(']');
        }
        return geometry.toString();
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
                        + TabGroupsCellRenderer.maxWidth(tree, tree.getPathForRow(row).getLastPathComponent())
                        + "; " + rowGeometry(),
                bounds.x + bounds.width <= visibleWidth);
    }

    public void testLongNameIsShortenedAndInTheTooltip() {
        JComponent rendered = (JComponent) render(row(LONG_NAME));
        assertEquals(LONG_NAME, rendered.getToolTipText());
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
