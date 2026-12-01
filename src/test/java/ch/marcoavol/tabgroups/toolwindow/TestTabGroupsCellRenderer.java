package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.LightVirtualFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.util.ui.JBUI;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Names are not shortened: the tree scrolls horizontally, the × stays at the right edge of its visible part, and the
 * whole row of a tab is shown on hover if its name is cut off there. The editor windows and the top groups are bold:
 * the modules, or the top packages if not grouped by module.
 */
public class TestTabGroupsCellRenderer extends BasePlatformTestCase {

    private static final String LONG_NAME = "a-module-with-a-name-much-longer-than-the-tool-window-is-wide-".repeat(4);
    private static final String SHORT_NAME = "app";
    private static final String LONG_PACKAGE = "com.example." + "a-package-with-a-long-name.".repeat(10) + "settings";
    private static final String LONG_FILE_NAME = "AFileWithANameMuchLongerThanTheToolWindowIsWide".repeat(4) + ".java";

    private TabGroupsTree tree;
    private JScrollPane scrollPane;
    private TabNamePopupContent popupContent;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        createTree(EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE, GroupingRule.FLATTEN));
    }

    private void createTree(Set<GroupingRule> rules) {
        createTree(rules, List.of(
                new TabEntry("1", null, null, "Main.java", LONG_NAME, "com.example", false, false),
                new TabEntry("2", null, null, "Util.java", SHORT_NAME, "com.example", false, false),
                new TabEntry(new LightVirtualFile(LONG_FILE_NAME, ""), null, null, LONG_FILE_NAME, SHORT_NAME, "com.example", false, false),
                new TabEntry("4", null, null, "Settings.java", SHORT_NAME, LONG_PACKAGE, false, false),
                new TabEntry(new LightVirtualFile("Short.java", ""), null, null, "Short.java", SHORT_NAME, "com.example",
                        false, false)));
    }

    private void createTree(Set<GroupingRule> rules, List<TabEntry> tabs) {
        TabTreeNode root = TabTreeBuilder.build(tabs, rules);
        ActionIconHandler actionIcons = new ActionIconHandler(getProject(), new TabCommands(() -> {}));
        FileColors fileColors = new FileColors(getProject(), getTestRootDisposable(), () -> {});
        tree = new TabGroupsTree(new DefaultTreeModel(toSwing(root)), actionIcons, fileColors);
        TabGroupsCellRenderer renderer = new TabGroupsCellRenderer(getProject(), actionIcons::isOverAction, fileColors::foregroundOf);
        tree.setCellRenderer(renderer);
        popupContent = new TabNamePopupContent(tree, renderer);
        // Expand all groups so that the package and file rows exist; rows added by an expansion come after it.
        for (int row = 0; row < tree.getRowCount(); row++) tree.expandRow(row);
        scrollPane = ScrollPaneFactory.createScrollPane(tree, true);
        scrollPane.setSize(300, 400);
        scrollPane.doLayout();
        scrollPane.getViewport().doLayout();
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

    /** The x of the first pixel of the action icon, which sits at the right edge of the visible part of the tree. */
    private int actionIconX() {
        Rectangle visible = tree.getVisibleRect();
        return visible.x + visible.width - ActionIcons.areaStart();
    }

    public void testNamesAreNotShortened() {
        assertEquals(LONG_NAME + "  1", text(render(row(LONG_NAME))));
        assertEquals(LONG_PACKAGE + "  1", text(render(row(LONG_PACKAGE))));
        assertEquals(LONG_FILE_NAME, text(render(row(LONG_FILE_NAME))));
    }

    public void testTreeScrollsHorizontallyForLongNames() {
        int visibleWidth = scrollPane.getViewport().getWidth();
        assertTrue("viewport not laid out", visibleWidth > 0);
        assertTrue("tree width " + tree.getPreferredSize().width + ", visible width " + visibleWidth,
                tree.getPreferredSize().width > visibleWidth);
    }

    /** Rows end at the right edge of the visible part of the tree, so the × is there for long and short rows alike. */
    public void testActionIconIsAtTheRightEdgeOfTheVisibleTree() {
        assertTrue("tree UI " + tree.getUI(), tree.getUI() instanceof DefaultTreeUI);
        for (int scrollX : new int[]{0, 150}) {
            scrollPane.getViewport().setViewPosition(new Point(scrollX, 0));
            for (String label : List.of(LONG_NAME, SHORT_NAME, LONG_FILE_NAME)) {
                TreePath path = tree.getPathForRow(row(label));
                assertTrue(label + " scrolled to " + scrollX, ActionIconHandler.isOverActionIcon(tree, path, actionIconX()));
                assertFalse(label + " scrolled to " + scrollX, ActionIconHandler.isOverActionIcon(tree, path, actionIconX() - 1));
            }
        }
    }

    /** A tab whose name is cut off at the right edge of the visible part of the tree is shown in the popup. */
    public void testCutOffTabIsInThePopup() {
        assertNotNull(popupContent.cutOffTab(row(LONG_FILE_NAME)));
    }

    /** Groups show no popup, so their expand handle stays free; their names stay cut off. */
    public void testGroupsHaveNoPopup() {
        assertNull(popupContent.cutOffTab(row(LONG_PACKAGE)));
        assertNull(popupContent.cutOffTab(row(LONG_NAME)));
    }

    public void testNameThatFitsHasNoPopup() {
        assertNull(popupContent.cutOffTab(row("Short.java")));
    }

    /** With "Show full path on mouse hover" in the Editor Tabs settings, the tooltip of a tab is its file's path. */
    public void testTooltipShowsTheFullPath() {
        UISettings settings = UISettings.getInstance();
        boolean before = settings.getShowTabsTooltips();
        try {
            settings.setShowTabsTooltips(true);
            JComponent rendered = (JComponent) render(row(LONG_FILE_NAME));
            assertEquals(fileOf(LONG_FILE_NAME).getPresentableUrl(), rendered.getToolTipText());
            assertNull(((JComponent) render(row(LONG_PACKAGE))).getToolTipText());
            settings.setShowTabsTooltips(false);
            assertNull(((JComponent) render(row(LONG_FILE_NAME))).getToolTipText());
        } finally {
            settings.setShowTabsTooltips(before);
        }
    }

    private VirtualFile fileOf(String label) {
        TabTreeNode node = TreeNodes.nodeOf(tree.getPathForRow(row(label)).getLastPathComponent());
        assertNotNull(node);
        return (VirtualFile) node.getEntry().file();
    }

    /** Whether a name is cut off is judged from where it starts: the platform's own hit test agrees on that. */
    public void testNameStart() {
        SimpleColoredComponent text = coloredText(render(row(LONG_FILE_NAME)));
        int start = ((TabGroupsCellRenderer) tree.getCellRenderer()).renderedTextStart();
        assertNotNull(text);
        assertEquals(0, text.findFragmentAt(start));
        assertTrue(text.findFragmentAt(start - 1) != 0);
    }

    /** The style of the group label (the first fragment; the second is the file count). */
    private int labelStyle(String label) {
        return labelStyle(row(label));
    }

    private int labelStyle(int row) {
        SimpleColoredComponent text = coloredText(render(row));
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

    public void testEditorWindowAndModuleNamesAreBold() {
        createTree(EnumSet.of(GroupingRule.MODULE), List.of(
                new TabEntry("1", "w1", "Editor 1", "Main.java", SHORT_NAME, "com.example", false, false),
                new TabEntry("2", "w2", "Editor 2", "Util.java", SHORT_NAME, "com.example", false, false)));
        assertTrue((labelStyle("Editor 1") & SimpleTextAttributes.STYLE_BOLD) != 0);
        assertTrue((labelStyle("Editor 2") & SimpleTextAttributes.STYLE_BOLD) != 0);
        assertTrue((labelStyle(SHORT_NAME) & SimpleTextAttributes.STYLE_BOLD) != 0);
    }

    public void testEditorWindowsButTheFirstHaveSpaceAbove() {
        createTree(EnumSet.of(GroupingRule.MODULE), List.of(
                new TabEntry("1", "w1", "Editor 1", "Main.java", SHORT_NAME, "com.example", false, false),
                new TabEntry("2", "w2", "Editor 2", "Util.java", SHORT_NAME, "com.example", false, false)));
        int height = tree.getRowBounds(row("Editor 1")).height;
        assertEquals(height, tree.getRowBounds(row("Main.java")).height);
        assertEquals(height + JBUI.scale(TabGroupsTree.WINDOW_GAP), tree.getRowBounds(row("Editor 2")).height);
    }

    public void testPackageNameIsNotBold() {
        assertEquals(0, labelStyle("com.example") & SimpleTextAttributes.STYLE_BOLD);
    }

    public void testTopPackageNameIsBoldWithoutModules() {
        createTree(EnumSet.of(GroupingRule.PACKAGE, GroupingRule.FLATTEN));
        assertTrue((labelStyle("com.example") & SimpleTextAttributes.STYLE_BOLD) != 0);
    }

    public void testNestedPackageNameIsNotBoldWithoutModules() {
        // Not flattened, so that packages are nested.
        createTree(EnumSet.of(GroupingRule.PACKAGE));
        boolean nested = false;
        for (int row = 0; row < tree.getRowCount(); row++) {
            TreePath path = tree.getPathForRow(row);
            TabTreeNode node = TreeNodes.nodeOf(path.getLastPathComponent());
            if (node == null || node.getKind() != TabTreeNode.Kind.DIRECTORY || path.getPathCount() == 2) continue;
            nested = true;
            assertEquals(node.getLabel(), 0, labelStyle(row) & SimpleTextAttributes.STYLE_BOLD);
        }
        assertTrue("no nested package", nested);
    }
}
