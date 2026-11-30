package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Iconable;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.ColoredTreeCellRenderer;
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
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicTreeUI;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Rectangle;
import java.util.IdentityHashMap;
import java.util.Map;

import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.nodeOf;

/**
 * Renders group nodes with their file count, module names in bold to tell them apart from packages, and tabs with icon, VCS status color and italics for the preview tab
 * (see {@link TabTextStyle}). Rows get an action icon on the right, like in the tab bar (see {@link ActionIcons}).
 * The space for it is always reserved so the row width does not change on hover. The Editor Tabs settings
 * <i>Show file icon</i>, <i>Show full path on mouse hover</i> and <i>Close button position</i> apply as in the tab bar.
 * <p>
 * A row is never wider than the visible part of the tree, so the action icon stays at its right edge: names that do
 * not fit are cut off with "…", and the tooltip shows the full name if it shows nothing else. Packages and directories
 * lose their start ("…tabgroups.settings"), as their last part tells them apart; other names lose their end.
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
    /** The shortened name or label the text renderer shows instead of the full one; {@code null} for the full one. */
    private @Nullable String shortenedLabel;
    /** How far the tree indents each level, measured by {@link #measureIndent}; -1 while not measured yet. */
    private int levelIndent = -1;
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
                append(shortenedLabel != null ? shortenedLabel : node.getLabel(), node.getKind() == TabTreeNode.Kind.MODULE
                        ? SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES : SimpleTextAttributes.REGULAR_ATTRIBUTES);
                append("  " + node.getFileCount(), SimpleTextAttributes.GRAYED_ATTRIBUTES);
            }
        }
    };
    private final JLabel action = new JLabel();
    private final NonOpaquePanel panel = new NonOpaquePanel(new BorderLayout());

    TabGroupsCellRenderer(@NotNull Project project, @NotNull HoverState hover, @NotNull TextColors textColors) {
        this.project = project;
        this.hover = hover;
        this.textColors = textColors;
        action.setBorder(JBUI.Borders.empty(0, ActionIcons.LEFT_GAP, 0, ActionIcons.RIGHT_GAP));
        panel.add(action, BorderLayout.EAST);
    }

    /** Forgets what was computed for the nodes of the previous tree. */
    void treeRebuilt() {
        groupInfos.clear();
    }

    /**
     * Measures how far the tree indents each level and has the rows measured again if that changed. The IDE's tree UI
     * indents by more than the child indents of {@link BasicTreeUI} (its painter adds room for the expand arrows), so
     * the indent is taken from a row the tree has laid out. Call it outside of rendering, e.g. after the tree is
     * rebuilt or resized; asking the tree for a row's bounds while it measures the rows could recurse.
     */
    void measureIndent(@NotNull JTree tree) {
        for (int row = 0; row < tree.getRowCount(); row++) {
            int depth = depth(tree, tree.getPathForRow(row).getLastPathComponent());
            Rectangle bounds = tree.getRowBounds(row);
            if (depth <= 0 || bounds == null) continue;
            int measured = (bounds.x - tree.getInsets().left) / depth;
            if (measured != levelIndent) {
                levelIndent = measured;
                measureRowsAgain(tree);
            }
            return;
        }
    }

    /** Clears the cached row sizes and repaints, so the rows are measured again, e.g. for a new visible width. */
    static void measureRowsAgain(@NotNull JTree tree) {
        // Setting the same indent does so, as the platform's TreeUtil.invalidateCacheAndRepaint does (an experimental API).
        if (tree.getUI() instanceof BasicTreeUI ui) ui.setLeftChildIndent(ui.getLeftChildIndent());
    }

    private GroupInfo groupInfo(TabTreeNode group) {
        return groupInfos.computeIfAbsent(group, node -> new GroupInfo(ActionIcons.hasClosableTabs(node), GroupIcons.of(node)));
    }

    @Override
    public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                  boolean leaf, int row, boolean hasFocus) {
        shortenedLabel = null;
        Component textComponent = text.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
        TabTreeNode node = nodeOf(value);
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT) return textComponent;
        panel.add(textComponent, BorderLayout.CENTER);
        boolean hovered = row == TreeHoverListener.getHoveredRow(tree);
        action.setForeground(RenderingUtil.getForeground(tree, selected));
        action.setIcon(node.getEntry() != null
                ? ActionIcons.forTab(node.getEntry(), hovered, hover.isOverAction())
                : ActionIcons.forGroup(node, groupInfo(node).closable(), hovered, hover.isOverAction()));
        String toolTip = text.getToolTipText();

        int maxTextWidth = maxWidth(tree, value) - action.getPreferredSize().width;
        if (maxTextWidth > 0 && text.getPreferredSize().width > maxTextWidth) {
            String full = node.getEntry() != null ? node.getEntry().name() : node.getLabel();
            boolean keepEnd = node.getKind() == TabTreeNode.Kind.DIRECTORY;
            shortenToFit(full, keepEnd, maxTextWidth, tree, value, selected, expanded, leaf, row, hasFocus);
            if (toolTip == null) toolTip = full;
        }
        panel.setToolTipText(toolTip);
        return panel;
    }

    /**
     * Renders the text with the longest start of {@code full} (or end, if {@code keepEnd}) that fits into
     * {@code maxTextWidth} with "…" (at least none of it).
     */
    private void shortenToFit(String full, boolean keepEnd, int maxTextWidth, JTree tree, Object value,
                              boolean selected, boolean expanded, boolean leaf, int row, boolean hasFocus) {
        int fitting = 0;
        int tooLong = full.length();
        while (tooLong - fitting > 1) {
            int length = (fitting + tooLong) >>> 1;
            shortenedLabel = shortened(full, length, keepEnd);
            text.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
            if (text.getPreferredSize().width <= maxTextWidth) fitting = length; else tooLong = length;
        }
        shortenedLabel = shortened(full, fitting, keepEnd);
        text.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
    }

    /** {@code length} characters of {@code full}, from its end with "…" before them or from its start with "…" after them. */
    private static String shortened(String full, int length, boolean keepEnd) {
        return keepEnd ? "…" + full.substring(full.length() - length) : full.substring(0, length) + "…";
    }

    /**
     * The widest a row may be so that it ends at the right edge of the visible part of the tree: the width of the
     * viewport less the row's indent. -1 if it is not known yet, e.g. before the tree is laid out.
     */
    int maxWidth(@NotNull JTree tree, Object value) {
        if (!(tree.getUI() instanceof BasicTreeUI ui)) return -1;
        int depth = depth(tree, value);
        if (depth < 0) return -1;
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, tree);
        int visibleWidth = viewport != null ? viewport.getWidth() : tree.getWidth();
        if (visibleWidth <= 0) return -1;
        // Until measured, as BasicTreeUI.getRowX: one indent per level.
        int indent = levelIndent > 0 ? levelIndent : ui.getLeftChildIndent() + ui.getRightChildIndent();
        return visibleWidth - tree.getInsets().left - tree.getInsets().right - depth * indent;
    }

    /** The number of indents before the row, counted from the first shown level; -1 for an unknown value. */
    private static int depth(@NotNull JTree tree, Object value) {
        if (!(value instanceof DefaultMutableTreeNode node)) return -1;
        return node.getLevel() - (tree.isRootVisible() ? 0 : 1) + (tree.getShowsRootHandles() ? 1 : 0);
    }

    private void renderFile(ColoredTreeCellRenderer renderer, TabEntry entry) {
        if (entry == null || !(entry.file() instanceof VirtualFile file) || !file.isValid()) return;
        UISettings settings = UISettings.getInstance();
        // "Show file icon" and "Show full path on mouse hover" in the Editor Tabs settings.
        renderer.setIcon(settings.getShowFileIconInTabs() ? IconUtil.getIcon(file, Iconable.ICON_FLAG_READ_STATUS, project) : null);
        renderer.append(shortenedLabel != null ? shortenedLabel : entry.name(), TabTextStyle.of(project, file, entry.preview(), textColors.foregroundOf(file)));
        renderer.setToolTipText(settings.getShowTabsTooltips() ? file.getPresentableUrl() : null);
    }
}
