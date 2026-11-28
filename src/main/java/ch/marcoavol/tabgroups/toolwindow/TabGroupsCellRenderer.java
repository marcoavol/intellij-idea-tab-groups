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
import com.intellij.util.IconUtil;
import org.jetbrains.annotations.NotNull;

import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import java.awt.Color;

/** Renders group nodes with their file count and tabs with icon, VCS status color and italics for the preview tab. */
final class TabGroupsCellRenderer extends ColoredTreeCellRenderer {

    private final Project project;

    TabGroupsCellRenderer(@NotNull Project project) {
        this.project = project;
    }

    @Override
    public void customizeCellRenderer(@NotNull JTree tree, Object value, boolean selected, boolean expanded,
                                      boolean leaf, int row, boolean hasFocus) {
        if (!(value instanceof DefaultMutableTreeNode treeNode) || !(treeNode.getUserObject() instanceof TabTreeNode node)) {
            return;
        }
        switch (node.getKind()) {
            case MODULE -> renderGroup(node, AllIcons.Nodes.Module);
            case DIRECTORY -> renderGroup(node, AllIcons.Nodes.Folder);
            case FILE -> renderFile(node.getEntry());
            case ROOT -> { }
        }
    }

    private void renderGroup(TabTreeNode node, javax.swing.Icon icon) {
        setIcon(icon);
        append(node.getLabel(), SimpleTextAttributes.REGULAR_ATTRIBUTES);
        append("  " + node.getFileCount(), SimpleTextAttributes.GRAYED_ATTRIBUTES);
    }

    private void renderFile(TabEntry entry) {
        if (entry == null || !(entry.file() instanceof VirtualFile file) || !file.isValid()) return;
        setIcon(IconUtil.getIcon(file, Iconable.ICON_FLAG_READ_STATUS, project));
        Color color = FileStatusManager.getInstance(project).getStatus(file).getColor();
        int style = entry.preview() ? SimpleTextAttributes.STYLE_ITALIC : SimpleTextAttributes.STYLE_PLAIN;
        append(entry.name(), new SimpleTextAttributes(style, color));
        setToolTipText(file.getPresentableUrl());
    }
}
