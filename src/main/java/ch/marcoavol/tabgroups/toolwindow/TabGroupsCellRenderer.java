package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Iconable;
import com.intellij.openapi.vcs.FileStatusManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.ColoredTreeCellRenderer;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.components.panels.NonOpaquePanel;
import com.intellij.util.IconUtil;
import com.intellij.util.ui.EmptyIcon;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;

/**
 * Renders group nodes with their file count and tabs with icon, VCS status color and italics for the preview tab.
 * Tabs get an action icon on the right, like in the tab bar: a pin for pinned tabs (click to unpin) and a close
 * button on hover for the others. Groups get a close button on hover that closes their unpinned tabs. The space for it is always reserved so the row width does not change on hover.
 */
final class TabGroupsCellRenderer implements TreeCellRenderer {

    /** Width of the action icon area at the right end of a tab row, including its left gap. */
    static final int ACTION_AREA_WIDTH = EmptyIcon.ICON_16.getIconWidth() + JBUI.scale(6);

    /** Tells the renderer which row the mouse is over, and whether it is over the action icon. */
    interface HoverState {
        int hoveredRow();

        boolean isOverAction();
    }

    private final Project project;
    private final HoverState hover;
    private final ColoredTreeCellRenderer text = new ColoredTreeCellRenderer() {
        @Override
        public void customizeCellRenderer(@NotNull JTree tree, Object value, boolean selected, boolean expanded,
                                          boolean leaf, int row, boolean hasFocus) {
            TabTreeNode node = nodeOf(value);
            if (node == null) return;
            switch (node.getKind()) {
                case WINDOW -> renderGroup(this, node, AllIcons.Actions.SplitVertically);
                case MODULE -> renderGroup(this, node, AllIcons.Nodes.Module);
                case DIRECTORY -> renderGroup(this, node, AllIcons.Nodes.Folder);
                case FILE -> renderFile(this, node.getEntry());
                case ROOT -> { }
            }
        }
    };
    private final JLabel action = new JLabel();
    private final NonOpaquePanel panel = new NonOpaquePanel(new BorderLayout());

    TabGroupsCellRenderer(@NotNull Project project, @NotNull HoverState hover) {
        this.project = project;
        this.hover = hover;
        action.setBorder(JBUI.Borders.emptyLeft(6));
        panel.add(action, BorderLayout.EAST);
    }

    @Override
    public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                  boolean leaf, int row, boolean hasFocus) {
        Component textComponent = text.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
        TabTreeNode node = nodeOf(value);
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT) return textComponent;
        panel.add(textComponent, BorderLayout.CENTER);
        boolean hovered = row == hover.hoveredRow();
        action.setIcon(node.getEntry() != null ? actionIcon(node.getEntry(), hovered) : groupActionIcon(node, hovered));
        panel.setToolTipText(text.getToolTipText());
        return panel;
    }

    private Icon actionIcon(TabEntry entry, boolean hovered) {
        if (entry.pinned()) return AllIcons.Actions.PinTab;
        if (hovered) return hover.isOverAction() ? AllIcons.Actions.CloseHovered : AllIcons.Actions.Close;
        return EmptyIcon.ICON_16;
    }

    private Icon groupActionIcon(TabTreeNode group, boolean hovered) {
        if (hovered && hasClosableTabs(group)) {
            return hover.isOverAction() ? AllIcons.Actions.CloseHovered : AllIcons.Actions.Close;
        }
        return EmptyIcon.ICON_16;
    }

    /** Whether closing the group would close anything, i.e. it has an unpinned tab. */
    static boolean hasClosableTabs(@NotNull TabTreeNode group) {
        return group.getEntries().stream().anyMatch(entry -> !entry.pinned());
    }

    static @Nullable TabTreeNode nodeOf(Object value) {
        return value instanceof DefaultMutableTreeNode treeNode && treeNode.getUserObject() instanceof TabTreeNode node ? node : null;
    }

    private static void renderGroup(ColoredTreeCellRenderer renderer, TabTreeNode node, Icon icon) {
        renderer.setIcon(icon);
        renderer.append(node.getLabel(), SimpleTextAttributes.REGULAR_ATTRIBUTES);
        renderer.append("  " + node.getFileCount(), SimpleTextAttributes.GRAYED_ATTRIBUTES);
    }

    private void renderFile(ColoredTreeCellRenderer renderer, TabEntry entry) {
        if (entry == null || !(entry.file() instanceof VirtualFile file) || !file.isValid()) return;
        renderer.setIcon(IconUtil.getIcon(file, Iconable.ICON_FLAG_READ_STATUS, project));
        Color color = FileStatusManager.getInstance(project).getStatus(file).getColor();
        int style = entry.preview() ? SimpleTextAttributes.STYLE_ITALIC : SimpleTextAttributes.STYLE_PLAIN;
        renderer.append(entry.name(), new SimpleTextAttributes(style, color));
        renderer.setToolTipText(file.getPresentableUrl());
    }
}
