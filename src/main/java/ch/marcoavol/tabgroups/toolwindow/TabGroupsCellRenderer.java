package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Iconable;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.ColoredTreeCellRenderer;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.components.panels.NonOpaquePanel;
import com.intellij.ui.hover.TreeHoverListener;
import com.intellij.ui.render.RenderingUtil;
import com.intellij.util.IconUtil;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JTree;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreeNode;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.util.IdentityHashMap;
import java.util.Map;

import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.nodeOf;

/**
 * Renders group nodes with their file count, the top groups (modules, or packages if not grouped by module) in bold,
 * and tabs with icon, VCS status color and italics for the preview tab (see {@link TabTextStyle}). Rows get an action
 * icon on the right, like in the tab bar (see {@link ActionIcons}). The space for it is always reserved so the row
 * width does not change on hover. The Editor Tabs settings <i>Show file icon</i> and <i>Show full path on mouse
 * hover</i> apply as in the tab bar.
 * <p>
 * Names are never shortened. The tree ends each row at the right edge of its visible part (see
 * {@link TabGroupsTree}), so the action icon stays there and long names are cut off under it; the tree scrolls
 * horizontally to show the rest, and on hover {@link TabNamePopup} shows the whole row.
 */
final class TabGroupsCellRenderer implements TreeCellRenderer {

    /** Tells the renderer whether the mouse is over the action icon of the hovered row. */
    interface HoverState {
        boolean isOverAction();
    }

    /**
     * The tab name colours, computed in the background (see {@link FileColors});
     * {@code null} while a file's colour is not known yet.
     */
    interface TextColors {
        @Nullable Color foregroundOf(@NotNull VirtualFile file);
    }

    /** What the renderer shows for a group; computed once per tree instead of on every repaint. */
    private record GroupInfo(boolean closable, @NotNull Icon icon) {
    }

    private final Project project;
    private final HoverState hover;
    private final TextColors textColors;
    /** Cleared by {@link #treeRebuilt()}; the nodes are immutable, so their info stays valid until then. */
    private final Map<TabTreeNode, GroupInfo> groupInfos = new IdentityHashMap<>();
    private final ColoredTreeCellRenderer text = new ColoredTreeCellRenderer() {
        @Override
        public void customizeCellRenderer(@NotNull JTree tree, Object value, boolean selected, boolean expanded,
                                          boolean leaf, int row, boolean hasFocus) {
            // The tooltip is not cleared with the text; only tabs set one, so a group would keep the previous tab's.
            setToolTipText(null);
            TabTreeNode node = nodeOf(value);
            if (node == null) return;
            if (node.getKind() == TabTreeNode.Kind.FILE) {
                renderFile(this, node.getEntry());
            } else if (node.getKind() != TabTreeNode.Kind.ROOT) {
                setIcon(groupInfo(node).icon());
                append(node.getLabel(), isBold(node, value)
                        ? SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES : SimpleTextAttributes.REGULAR_ATTRIBUTES);
                append("  " + node.getFileCount(), SimpleTextAttributes.GRAYED_ATTRIBUTES);
            }
        }
    };
    private final JLabel action = new JLabel();
    private final NonOpaquePanel panel = new NonOpaquePanel(new BorderLayout()) {
        /** At least as high as the theme's rows, as the tree takes each row's height from here, plus the space above. */
        @Override
        public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize();
            size.height = Math.max(size.height, JBUI.CurrentTheme.Tree.rowHeight() + getInsets().top);
            return size;
        }
    };

    TabGroupsCellRenderer(@NotNull Project project, @NotNull HoverState hover, @NotNull TextColors textColors) {
        this.project = project;
        this.hover = hover;
        this.textColors = textColors;
        action.setBorder(JBUI.Borders.empty(0, ActionIcons.LEFT_GAP, 0, ActionIcons.RIGHT_GAP));
        panel.add(action, BorderLayout.EAST);
    }

    /**
     * Whether the group is bold: the editor windows, and the groups at the top, below the windows if there are any:
     * the modules, or the packages if the tabs are not grouped by module.
     */
    private static boolean isBold(@NotNull TabTreeNode node, Object value) {
        TabTreeNode parent = value instanceof TreeNode treeNode ? nodeOf(treeNode.getParent()) : null;
        return parent != null
                && (parent.getKind() == TabTreeNode.Kind.ROOT || parent.getKind() == TabTreeNode.Kind.WINDOW);
    }

    /** Forgets what was computed for the nodes of the previous tree. */
    void treeRebuilt() {
        groupInfos.clear();
    }

    private GroupInfo groupInfo(TabTreeNode group) {
        return groupInfos.computeIfAbsent(group, node -> new GroupInfo(ActionIcons.hasClosableTabs(node), GroupIcons.of(node)));
    }

    @Override
    public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                  boolean leaf, int row, boolean hasFocus) {
        Component textComponent = text.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
        TabTreeNode node = nodeOf(value);
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT) return textComponent;
        panel.add(textComponent, BorderLayout.CENTER);
        panel.setBorder(TabGroupsTree.isSeparatedWindow(node, row) ? JBUI.Borders.emptyTop(TabGroupsTree.WINDOW_GAP) : null);
        boolean hovered = row == TreeHoverListener.getHoveredRow(tree);
        action.setForeground(RenderingUtil.getForeground(tree, selected));
        action.setIcon(node.getEntry() != null
                ? ActionIcons.forTab(node.getEntry(), hovered, hover.isOverAction())
                : ActionIcons.forGroup(node, groupInfo(node).closable(), hovered, hover.isOverAction()));
        panel.setToolTipText(text.getToolTipText());
        return panel;
    }

    private void renderFile(ColoredTreeCellRenderer renderer, TabEntry entry) {
        if (entry == null || !(entry.file() instanceof VirtualFile file) || !file.isValid()) return;
        UISettings settings = UISettings.getInstance();
        // "Show file icon" and "Show full path on mouse hover" in the Editor Tabs settings.
        renderer.setIcon(settings.getShowFileIconInTabs() ? IconUtil.getIcon(file, Iconable.ICON_FLAG_READ_STATUS, project) : null);
        renderer.append(entry.name(), TabTextStyle.of(project, file, entry.preview(), textColors.foregroundOf(file)));
        renderer.setToolTipText(settings.getShowTabsTooltips() ? file.getPresentableUrl() : null);
    }

    /** The text of the row rendered last: icon, name, styles and font, for {@link TabNamePopup}. */
    @NotNull SimpleColoredComponent renderedText() {
        return text;
    }

    /** Where the name starts in the row rendered last, from the left edge of the row: after the icon and gaps. */
    int renderedTextStart() {
        int start = text.getInsets().left + text.getIpad().left;
        if (text.getMyBorder() != null) start += text.getMyBorder().getBorderInsets(text).left;
        Icon icon = text.getIcon();
        if (icon != null && !text.isIconOnTheRight()) start += icon.getIconWidth() + text.getIconTextGap();
        return start;
    }
}
