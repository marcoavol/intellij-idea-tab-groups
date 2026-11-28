package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.icons.AllIcons;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.editor.colors.CodeInsightColors;
import com.intellij.openapi.editor.colors.ColorKey;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.editor.markup.TextAttributes;
import com.intellij.openapi.fileEditor.impl.EditorTabColorProvider;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Iconable;
import com.intellij.openapi.vcs.FileStatusManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.problems.WolfTheProblemSolver;
import com.intellij.ui.BadgeIcon;
import com.intellij.ui.ColorUtil;
import com.intellij.ui.ColoredTreeCellRenderer;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.components.panels.NonOpaquePanel;
import com.intellij.ui.render.RenderingUtil;
import com.intellij.ui.scale.JBUIScale;
import com.intellij.ui.tree.ui.DefaultTreeUI;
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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Renders group nodes with their file count and tabs with icon, VCS status color and italics for the preview tab.
 * Tabs get an action icon on the right, like in the tab bar: a pin for pinned tabs (click to unpin) and a close
 * button on hover for the others; the button gets the usual rounded hover background. Groups get a close button on
 * hover that closes their unpinned tabs, pinned groups a pin instead (click to unpin). The space for it is always
 * reserved so the row width does not change on hover.
 */
final class TabGroupsCellRenderer implements TreeCellRenderer {

    /** Gap between the text and the action icon. */
    private static final int ACTION_LEFT_GAP = 6;
    /**
     * Space right of the action icon. The IDE's tree draws the selection {@link DefaultTreeUI#HORIZONTAL_SELECTION_OFFSET}
     * short of the right edge; the extra pixels keep the icon inside the selection like the × in an editor tab.
     */
    private static final int ACTION_RIGHT_GAP = DefaultTreeUI.HORIZONTAL_SELECTION_OFFSET + 4;

    /** Hit area of the action icon, measured from the right end of the renderer: [right - start, right - end). */
    static int actionAreaStart() {
        return JBUI.scale(ACTION_RIGHT_GAP) + ActionIcon.width();
    }

    static int actionAreaEnd() {
        return JBUI.scale(ACTION_RIGHT_GAP);
    }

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
                case MODULE -> renderModuleGroup(this, node);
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
        action.setBorder(JBUI.Borders.empty(0, ACTION_LEFT_GAP, 0, ACTION_RIGHT_GAP));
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
        action.setForeground(RenderingUtil.getForeground(tree, selected));
        action.setIcon(node.getEntry() != null ? actionIcon(node.getEntry(), hovered) : groupActionIcon(node, hovered));
        panel.setToolTipText(text.getToolTipText());
        return panel;
    }

    /**
     * Like the tab bar with <i>Mark modified</i> on: a modified tab shows a dot in place of the ×, a modified pinned
     * tab a dot on its pin (see the platform's {@code CloseTab}). On hover the × replaces the dot, so it can be closed.
     */
    private Icon actionIcon(TabEntry entry, boolean hovered) {
        boolean modified = UISettings.getInstance().getMarkModifiedTabsWithAsterisk() && OpenTabs.isModified(entry);
        if (entry.pinned()) {
            Icon pin = modified ? new BadgeIcon(AllIcons.Actions.PinTab, JBUI.CurrentTheme.IconBadge.INFORMATION)
                                : AllIcons.Actions.PinTab;
            return new ActionIcon(pin, hovered && hover.isOverAction());
        }
        if (hovered) return new ActionIcon(AllIcons.Actions.Close, hover.isOverAction());
        if (modified) return new ActionIcon(new ModifiedDotIcon(), false);
        return new ActionIcon(null, false);
    }

    /** The tab bar's dot for modified tabs: a 6 px circle in the badge colour, centred in a 16 px icon. */
    private static final class ModifiedDotIcon implements Icon {
        private static final float DIAMETER = 6f;

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(JBUI.CurrentTheme.IconBadge.INFORMATION);
                float diameter = JBUIScale.scale(DIAMETER);
                float inset = (getIconWidth() - diameter) / 2;
                g2.fill(new Ellipse2D.Float(x + inset, y + inset, diameter, diameter));
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return EmptyIcon.ICON_16.getIconWidth();
        }

        @Override
        public int getIconHeight() {
            return EmptyIcon.ICON_16.getIconHeight();
        }
    }

    private Icon groupActionIcon(TabTreeNode group, boolean hovered) {
        if (group.isPinned()) return new ActionIcon(AllIcons.Actions.PinTab, hovered && hover.isOverAction());
        if (hovered && hasClosableTabs(group)) return new ActionIcon(AllIcons.Actions.Close, hover.isOverAction());
        return new ActionIcon(null, false);
    }

    /**
     * The × or pin with a small padding, and a rounded hover background (like toolbar and tab buttons) while the mouse
     * is over it. Always the same size, so the row width does not change on hover.
     */
    private static final class ActionIcon implements Icon {
        private static final int PADDING = 2;
        private static final int ARC = 4;
        private static final double HOVER_ALPHA = 0.18;

        private final @Nullable Icon icon;
        private final boolean hovered;

        ActionIcon(@Nullable Icon icon, boolean hovered) {
            this.icon = icon;
            this.hovered = hovered;
        }

        static int width() {
            return EmptyIcon.ICON_16.getIconWidth() + 2 * JBUI.scale(PADDING);
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            if (icon == null) return;
            if (hovered) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    // A translucent overlay of the row's text colour, so the button stands out on the hovered
                    // row background (which uses the same colour as a toolbar button) and on the selection.
                    g2.setColor(ColorUtil.withAlpha(c.getForeground(), HOVER_ALPHA));
                    int arc = JBUI.scale(ARC);
                    g2.fillRoundRect(x, y, getIconWidth(), getIconHeight(), arc, arc);
                } finally {
                    g2.dispose();
                }
            }
            int padding = JBUI.scale(PADDING);
            icon.paintIcon(c, g, x + padding, y + padding);
        }

        @Override
        public int getIconWidth() {
            return width();
        }

        @Override
        public int getIconHeight() {
            return width();
        }
    }

    /** Whether closing the group would close anything, i.e. it has an unpinned tab outside pinned subgroups. */
    static boolean hasClosableTabs(@NotNull TabTreeNode group) {
        return !group.getClosableEntries().isEmpty();
    }

    static @Nullable TabTreeNode nodeOf(Object value) {
        return value instanceof DefaultMutableTreeNode treeNode && treeNode.getUserObject() instanceof TabTreeNode node ? node : null;
    }

    private static void renderGroup(ColoredTreeCellRenderer renderer, TabTreeNode node, Icon icon) {
        renderGroup(renderer, node, icon, null);
    }

    /**
     * A module of the project, or an external library: like in the Project view's "External Libraries", a JDK's Java
     * module (e.g. {@code java.base}) gets the JDK's name as a grey hint ({@code < 18 >}).
     */
    private static void renderModuleGroup(ColoredTreeCellRenderer renderer, TabTreeNode node) {
        String library = TabTreeBuilder.libraryOf(node);
        if (library == null) {
            renderGroup(renderer, node, AllIcons.Nodes.Module);
        } else {
            renderGroup(renderer, node, AllIcons.Nodes.PpLibFolder, library.equals(node.getLabel()) ? null : library);
        }
    }

    private static void renderGroup(ColoredTreeCellRenderer renderer, TabTreeNode node, Icon icon, @Nullable String hint) {
        renderer.setIcon(icon);
        renderer.append(node.getLabel(), SimpleTextAttributes.REGULAR_ATTRIBUTES);
        if (hint != null) renderer.append(" " + hint, SimpleTextAttributes.GRAYED_ATTRIBUTES);
        renderer.append("  " + node.getFileCount(), SimpleTextAttributes.GRAYED_ATTRIBUTES);
    }

    /**
     * The colours of the tab bar (see the platform's {@code EditorsSplitters.applyTabColor}): the VCS file status
     * colour (e.g. blue for modified, green for added), overridden by an {@link EditorTabColorProvider}, a red wavy
     * underline for files with errors, and italics for the preview tab.
     */
    private SimpleTextAttributes tabTextAttributes(VirtualFile file, boolean preview) {
        EditorColorsScheme scheme = EditorColorsManager.getInstance().getSchemeForCurrentUITheme();
        Color color = FileStatusManager.getInstance(project).getStatus(file).getColor();
        for (EditorTabColorProvider provider : EditorTabColorProvider.EP_NAME.getExtensionList()) {
            ColorKey key = provider.getEditorTabForegroundColor(project, file);
            if (key != null) {
                Color providerColor = scheme.getColor(key);
                if (providerColor != null) color = providerColor;
                break;
            }
        }
        int style = preview ? SimpleTextAttributes.STYLE_ITALIC : SimpleTextAttributes.STYLE_PLAIN;
        Color waveColor = null;
        if (WolfTheProblemSolver.getInstance(project).isProblemFile(file)) {
            TextAttributes errors = scheme.getAttributes(CodeInsightColors.ERRORS_ATTRIBUTES);
            waveColor = errors != null ? errors.getEffectColor() : null;
            if (waveColor != null) style |= SimpleTextAttributes.STYLE_WAVED;
        }
        return new SimpleTextAttributes(null, color, waveColor, style);
    }

    private void renderFile(ColoredTreeCellRenderer renderer, TabEntry entry) {
        if (entry == null || !(entry.file() instanceof VirtualFile file) || !file.isValid()) return;
        renderer.setIcon(IconUtil.getIcon(file, Iconable.ICON_FLAG_READ_STATUS, project));
        renderer.append(entry.name(), tabTextAttributes(file, entry.preview()));
        renderer.setToolTipText(file.getPresentableUrl());
    }
}
