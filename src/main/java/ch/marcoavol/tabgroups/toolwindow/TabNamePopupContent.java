package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.render.RenderingUtil;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Insets;
import java.awt.Rectangle;

import static ch.marcoavol.tabgroups.toolwindow.TabGroupsTree.selectionOffset;

/**
 * What the popup of {@link TabNamePopup} shows: the icon, the whole name and the action icon (× or pin) of a tab,
 * copied from the tree's renderer, on the background the tree paints for the row. It also tells whether a row is a
 * tab whose name is cut off at all.
 */
final class TabNamePopupContent {

    private final TabGroupsTree tree;
    private final TabGroupsCellRenderer renderer;
    private final SimpleColoredComponent text = new SimpleColoredComponent();
    private final JLabel action = new JLabel();
    private final JPanel panel = new JPanel(new BorderLayout());
    /** Measures the width of the name. */
    private final SimpleColoredComponent measure = new SimpleColoredComponent();
    /** The tab shown, for its action icon. */
    private @Nullable TabEntry entry;
    /** Whether the mouse is over the action icon. */
    private boolean overAction;

    /**
     * A tab whose name is cut off, as it is rendered right now.
     *
     * @param bounds    the bounds of the row in the tree
     * @param nameWidth the width of the whole name
     * @param iconWidth the width of the icon in front of the name, with its gap; 0 for none
     */
    record CutOffTab(@NotNull TreePath path, @NotNull Rectangle bounds, boolean selected, int nameWidth,
                     int iconWidth) {
    }

    TabNamePopupContent(@NotNull TabGroupsTree tree, @NotNull TabGroupsCellRenderer renderer) {
        this.tree = tree;
        this.renderer = renderer;
        text.setOpaque(false);
        text.setMyBorder(null);
        measure.setIpad(new Insets(0, 0, 0, 0));
        measure.setMyBorder(null);
        // The action icon as in the row, but ending where the selection ends instead of at the edge of the tree.
        action.setBorder(new EmptyBorder(0, JBUI.scale(ActionIcons.LEFT_GAP), 0,
                JBUI.scale(ActionIcons.RIGHT_GAP) - selectionOffset()));
        panel.add(text, BorderLayout.CENTER);
        panel.add(action, BorderLayout.EAST);
    }

    /** The component that shows it all; the components inside get the mouse events too. */
    @NotNull JComponent component() {
        return panel;
    }

    JComponent[] mouseTargets() {
        return new JComponent[]{panel, text, action};
    }

    /** The space between the end of the name and the end of the selection, for the action icon. */
    static int actionWidth() {
        return ActionIcons.areaStart() + JBUI.scale(ActionIcons.LEFT_GAP) - selectionOffset();
    }

    /**
     * The row if it is a tab whose name is cut off at either edge of the visible part of the tree, else null. Renders
     * the row, so that {@link #show} can copy it.
     */
    @Nullable CutOffTab cutOffTab(int row) {
        TreePath path = tree.getPathForRow(row);
        TabTreeNode node = path == null ? null : TreeNodes.nodeOf(path.getLastPathComponent());
        Rectangle bounds = path == null ? null : tree.getPathBounds(path);
        // Only tabs: a group keeps its expand handle free and stays cut off.
        if (node == null || node.getKind() != TabTreeNode.Kind.FILE || bounds == null) return null;
        boolean selected = tree.isRowSelected(row);
        Object value = path.getLastPathComponent();
        tree.getCellRenderer().getTreeCellRendererComponent(tree, value, selected, tree.isExpanded(row),
                tree.getModel().isLeaf(value), row, tree.hasFocus());
        SimpleColoredComponent rendered = renderer.renderedText();
        measure.setFont(rendered.getFont());
        measure.clear();
        copyFragments(rendered, measure);
        int nameWidth = measure.getPreferredSize().width;

        int textStart = bounds.x + renderer.renderedTextStart();
        int textEnd = tree.selectionEnd() - actionWidth();
        if (textStart >= tree.getVisibleRect().x && textStart + nameWidth <= textEnd) return null;
        Icon icon = rendered.getIcon();
        int iconWidth = icon == null ? 0 : icon.getIconWidth() + rendered.getIconTextGap();
        return new CutOffTab(path, bounds, selected, nameWidth, iconWidth);
    }

    /** Shows the tab just measured by {@link #cutOffTab}, with its name starting at nameX. */
    void show(@NotNull CutOffTab tab, int nameX) {
        SimpleColoredComponent rendered = renderer.renderedText();
        text.clear();
        text.setFont(rendered.getFont());
        text.setForeground(rendered.getForeground());
        text.setIcon(rendered.getIcon());
        text.setIconTextGap(rendered.getIconTextGap());
        // The same space above and below as in the tree, so that icon and text are at the same height.
        Insets ipad = rendered.getIpad();
        Insets insets = rendered.getInsets();
        text.setIpad(new Insets(ipad.top + insets.top, nameX - tab.iconWidth(), ipad.bottom + insets.bottom, 0));
        copyFragments(rendered, text);
        entry = TreeNodes.entryOf(tab.path().getLastPathComponent());
        updateActionIcon();
        panel.setBackground(backgroundOf(tab.path(), tab.selected()));
        panel.repaint();
    }

    void setOverAction(boolean over) {
        if (over == overAction) return;
        overAction = over;
        updateActionIcon();
    }

    /** The action icon of the tab as when it is hovered: the popup is only shown for the hovered row. */
    private void updateActionIcon() {
        if (entry != null) action.setIcon(ActionIcons.forTab(entry, true, overAction));
    }

    /** The background the tree paints for the row: selected, hovered or with the colour of its file. */
    private @NotNull Color backgroundOf(@NotNull TreePath path, boolean selected) {
        if (selected) return RenderingUtil.getBackground(tree, true);
        Color hover = RenderingUtil.getHoverBackground(tree);
        if (hover != null) return hover;
        Color fileColor = tree.getFileColorFor(path.getLastPathComponent());
        return fileColor != null ? fileColor : RenderingUtil.getBackground(tree);
    }

    private static void copyFragments(@NotNull SimpleColoredComponent from, @NotNull SimpleColoredComponent to) {
        SimpleColoredComponent.ColoredIterator fragments = from.iterator();
        while (fragments.hasNext()) {
            fragments.next();
            to.append(fragments.getFragment(), fragments.getTextAttributes());
        }
    }
}
