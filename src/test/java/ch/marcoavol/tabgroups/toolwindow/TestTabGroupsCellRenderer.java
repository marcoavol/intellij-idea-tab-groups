package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.testFramework.LightVirtualFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.tree.ui.DefaultTreeUI;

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

/**
 * Names are not shortened: the tree scrolls horizontally, the × stays at the right edge of its visible part, and the
 * hover popup shows a name that is cut off there, and the directory of a tab's file. Module names are bold, package names are not.
 */
public class TestTabGroupsCellRenderer extends BasePlatformTestCase {

    private static final String LONG_NAME = "a-module-with-a-name-much-longer-than-the-tool-window-is-wide-".repeat(4);
    private static final String SHORT_NAME = "app";
    private static final String LONG_PACKAGE = "com.example." + "a-package-with-a-long-name.".repeat(10) + "settings";
    private static final String LONG_FILE_NAME = "AFileWithANameMuchLongerThanTheToolWindowIsWide".repeat(4) + ".java";

    private TabGroupsTree tree;
    private JScrollPane scrollPane;
    private TabPathPopup popup;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "Main.java", LONG_NAME, "com.example", false, false),
                new TabEntry("2", null, null, "Util.java", SHORT_NAME, "com.example", false, false),
                new TabEntry(new LightVirtualFile(LONG_FILE_NAME, ""), null, null, LONG_FILE_NAME, SHORT_NAME, "com.example", false, false),
                new TabEntry("4", null, null, "Settings.java", SHORT_NAME, LONG_PACKAGE, false, false),
                new TabEntry(myFixture.addFileToProject("pkg/Path.java", "").getVirtualFile(), null, null,
                        "Path.java", SHORT_NAME, "pkg", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE, GroupingRule.FLATTEN));
        ActionIconHandler actionIcons = new ActionIconHandler(getProject(), new TabCommands(() -> {}));
        FileColors fileColors = new FileColors(getProject(), getTestRootDisposable(), () -> {});
        tree = new TabGroupsTree(new DefaultTreeModel(toSwing(root)), actionIcons, fileColors);
        TabGroupsCellRenderer renderer = new TabGroupsCellRenderer(getProject(), actionIcons::isOverAction, fileColors::foregroundOf);
        tree.setCellRenderer(renderer);
        popup = new TabPathPopup(tree, renderer, getTestRootDisposable());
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

    /** A group has no path; its name is shown in the hover popup only if it is cut off. */
    public void testCutOffNameIsInThePopup() {
        TabPathPopup.Content content = popup.contentOf(row(LONG_PACKAGE));
        assertNotNull(content);
        assertTrue(content.cutOff());
        assertEquals("", content.directory());
        assertEquals(0, content.pathWidth());
    }

    public void testNameThatFitsHasNoPopup() {
        assertNull(popup.contentOf(row(SHORT_NAME)));
    }

    /** With "Show full path on mouse hover", a tab shows the directory of its file in front of its name. */
    public void testTabShowsItsDirectory() {
        TabPathPopup.Content content = popup.contentOf(row("Path.java"));
        assertNotNull(content);
        assertFalse(content.cutOff());
        assertTrue(content.directory(), content.directory().endsWith("pkg/"));
        assertTrue(content.pathWidth() > 0);
        assertEquals(tree.getPathBounds(tree.getPathForRow(row("Path.java"))).x + renderedTextStart(row("Path.java")),
                content.textStart());
    }

    public void testNoDirectoryWithoutShowFullPath() {
        UISettings settings = UISettings.getInstance();
        boolean before = settings.getShowTabsTooltips();
        settings.setShowTabsTooltips(false);
        try {
            assertNull(popup.contentOf(row("Path.java")));
        } finally {
            settings.setShowTabsTooltips(before);
        }
    }

    /** Where the name starts in the row: after the file icon and its gap. */
    private int renderedTextStart(int row) {
        SimpleColoredComponent text = coloredText(render(row));
        assertNotNull(text);
        int iconWidth = text.getIcon() == null ? 0 : text.getIcon().getIconWidth() + text.getIconTextGap();
        return text.getInsets().left + text.getIpad().left + iconWidth;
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
