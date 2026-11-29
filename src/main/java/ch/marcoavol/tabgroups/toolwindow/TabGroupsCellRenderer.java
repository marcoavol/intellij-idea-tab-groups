package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.Area;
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
import com.intellij.ui.ColoredTreeCellRenderer;
import com.intellij.ui.IconManager;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.components.panels.NonOpaquePanel;
import com.intellij.ui.hover.TreeHoverListener;
import com.intellij.ui.render.RenderingUtil;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.util.IconUtil;
import com.intellij.util.ui.EmptyIcon;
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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders group nodes with their file count and tabs with icon, VCS status color and italics for the preview tab.
 * Tabs get an action icon on the right, like in the tab bar: a pin for pinned tabs (click to unpin) and a close
 * button on hover for the others, which turns into the tab bar's round hovered close button when the mouse is over
 * it. Groups get a close button on hover that closes their unpinned tabs, pinned groups a pin instead (click to
 * unpin). The space for it is always reserved so the row width does not change on hover. All icons are the
 * platform's own. The Editor Tabs settings <i>Show file icon</i>, <i>Show full path on mouse hover</i> and
 * <i>Close button position</i> apply as in the tab bar.
 * <p>
 * A row is never wider than the visible part of the tree, so the action icon stays at its right edge: names that do
 * not fit are cut off with "…", and the tooltip shows the full name if it shows nothing else.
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
        return JBUI.scale(ACTION_RIGHT_GAP) + EmptyIcon.ICON_16.getIconWidth();
    }

    static int actionAreaEnd() {
        return JBUI.scale(ACTION_RIGHT_GAP);
    }

    /** Tells the renderer whether the mouse is over the action icon of the hovered row. */
    interface HoverState {
        boolean isOverAction();
    }

    /**
     * The tab name colours, computed in the background by the panel (see {@code TabGroupsPanel.updateFileColors});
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
    private final ColoredTreeCellRenderer text = new ColoredTreeCellRenderer() {
        @Override
        public void customizeCellRenderer(@NotNull JTree tree, Object value, boolean selected, boolean expanded,
                                          boolean leaf, int row, boolean hasFocus) {
            TabTreeNode node = nodeOf(value);
            if (node == null) return;
            if (node.getKind() == TabTreeNode.Kind.FILE) {
                renderFile(this, node.getEntry());
            } else if (node.getKind() != TabTreeNode.Kind.ROOT) {
                setIcon(groupInfo(node).icon());
                append(shortenedLabel != null ? shortenedLabel : node.getLabel(), SimpleTextAttributes.REGULAR_ATTRIBUTES);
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
        action.setBorder(JBUI.Borders.empty(0, ACTION_LEFT_GAP, 0, ACTION_RIGHT_GAP));
        panel.add(action, BorderLayout.EAST);
    }

    /** Forgets what was computed for the nodes of the previous tree. */
    void treeRebuilt() {
        groupInfos.clear();
    }

    private GroupInfo groupInfo(TabTreeNode group) {
        return groupInfos.computeIfAbsent(group, node -> new GroupInfo(hasClosableTabs(node), groupIcon(node)));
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
        action.setIcon(node.getEntry() != null ? actionIcon(node.getEntry(), hovered) : groupActionIcon(node, hovered));
        String toolTip = text.getToolTipText();

        int maxTextWidth = maxWidth(tree, value) - action.getPreferredSize().width;
        if (maxTextWidth > 0 && text.getPreferredSize().width > maxTextWidth) {
            String full = node.getEntry() != null ? node.getEntry().name() : node.getLabel();
            // The longest start of the name that fits with "…" (at least none of it).
            int fitting = 0;
            int tooLong = full.length();
            while (tooLong - fitting > 1) {
                int length = (fitting + tooLong) >>> 1;
                shortenedLabel = full.substring(0, length) + "…";
                text.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
                if (text.getPreferredSize().width <= maxTextWidth) fitting = length; else tooLong = length;
            }
            shortenedLabel = full.substring(0, fitting) + "…";
            text.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
            if (toolTip == null) toolTip = full;
        }
        panel.setToolTipText(toolTip);
        return panel;
    }

    /**
     * The widest a row may be so that it ends at the right edge of the visible part of the tree: the width of the
     * viewport less the row's indent. -1 if it is not known yet, e.g. before the tree is laid out.
     */
    static int maxWidth(@NotNull JTree tree, Object value) {
        if (!(value instanceof DefaultMutableTreeNode node) || !(tree.getUI() instanceof BasicTreeUI ui)) return -1;
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, tree);
        int visibleWidth = viewport != null ? viewport.getWidth() : tree.getWidth();
        if (visibleWidth <= 0) return -1;
        // As BasicTreeUI.getRowX: one indent per level, counted from the first shown level.
        int depth = node.getLevel() - (tree.isRootVisible() ? 0 : 1) + (tree.getShowsRootHandles() ? 1 : 0);
        int indent = ui.getLeftChildIndent() + ui.getRightChildIndent();
        return visibleWidth - tree.getInsets().left - tree.getInsets().right - depth * indent;
    }

    /**
     * Like the tab bar with <i>Mark modified</i> on (see the platform's {@code CloseTab}): a modified tab shows a dot in
     * place of the ×, a modified pinned tab a dot on its pin. On hover the × replaces the dot, so it can be closed.
     */
    private Icon actionIcon(TabEntry entry, boolean hovered) {
        boolean modified = UISettings.getInstance().getMarkModifiedTabsWithAsterisk() && OpenTabs.isModified(entry);
        if (entry.pinned()) {
            return modified
                    ? IconManager.getInstance().withIconBadge(AllIcons.Actions.PinTab, JBUI.CurrentTheme.IconBadge.INFORMATION)
                    : AllIcons.Actions.PinTab;
        }
        if (!showsCloseButton()) return EmptyIcon.ICON_16;
        if (hovered) return closeIcon();
        if (modified) return modifiedIcon();
        return EmptyIcon.ICON_16;
    }

    /**
     * <i>Close button position</i> in the Editor Tabs settings is not <i>None</i>. As in the tab bar (see the platform's
     * {@code EditorTabLabel.isShowTabActions}), with <i>None</i> only pinned tabs and groups keep their action icon,
     * the pin; the others show neither the × nor the modified dot. <i>Left</i> is treated like <i>Right</i>.
     */
    static boolean showsCloseButton() {
        return UISettings.getInstance().getShowCloseButton();
    }

    /** The modified dot (13 px), centred in the space of the other icons (at the current scale). */
    private static Icon modifiedIcon() {
        return IconUtil.toSize(AllIcons.General.Modified,
                EmptyIcon.ICON_16.getIconWidth(), EmptyIcon.ICON_16.getIconHeight());
    }

    private Icon groupActionIcon(TabTreeNode group, boolean hovered) {
        if (group.isPinned()) return AllIcons.Actions.PinTab;
        if (hovered && showsCloseButton() && groupInfo(group).closable()) return closeIcon();
        return EmptyIcon.ICON_16;
    }

    /** The ×, as the tab bar's round hovered close button while the mouse is over it. */
    private Icon closeIcon() {
        return hover.isOverAction() ? AllIcons.Actions.CloseHovered : AllIcons.Actions.Close;
    }

    /** Whether closing the group would close anything, i.e. it has an unpinned tab outside pinned subgroups. */
    static boolean hasClosableTabs(@NotNull TabTreeNode group) {
        return !group.getClosableEntries().isEmpty();
    }

    static @Nullable TabTreeNode nodeOf(Object value) {
        return value instanceof DefaultMutableTreeNode treeNode && treeNode.getUserObject() instanceof TabTreeNode node ? node : null;
    }

    private static Icon groupIcon(TabTreeNode node) {
        return switch (node.getKind()) {
            case WINDOW -> AllIcons.Actions.SplitVertically;
            case MODULE -> moduleIcon(node);
            default -> directoryIcon(node);
        };
    }

    /**
     * The icon of a directory group, as in the Project view: the package icon for packages of the project's source
     * roots, the folder icon for other directories (e.g. {@code .idea} or scratch folders) and for library packages.
     */
    private static Icon directoryIcon(TabTreeNode node) {
        List<TabEntry> entries = node.getEntries();
        boolean projectPackage = !entries.isEmpty() && entries.stream()
                .allMatch(entry -> entry.directorySeparator() == '.' && entry.area() == null);
        return projectPackage ? AllIcons.Nodes.Package : AllIcons.Nodes.Folder;
    }

    /** A module of the project, or an area such as "External Libraries" with its icon in the Project view. */
    private static Icon moduleIcon(TabTreeNode node) {
        Area area = TabTreeBuilder.areaOf(node);
        if (area == null) return AllIcons.Nodes.Module;
        return switch (area) {
            case EXTERNAL_LIBRARIES -> AllIcons.Nodes.PpLibFolder;
            case SCRATCHES_AND_CONSOLES -> AllIcons.Scope.Scratches;
        };
    }

    /**
     * The colours of the tab bar (see the platform's {@code EditorsSplitters.applyTabColor}): the name colour (see
     * {@link #foregroundColor}), a red wavy underline for files with errors, and italics for the preview tab.
     */
    private SimpleTextAttributes tabTextAttributes(VirtualFile file, boolean preview) {
        EditorColorsScheme scheme = EditorColorsManager.getInstance().getSchemeForCurrentUITheme();
        Color color = textColors.foregroundOf(file);
        if (color == null) color = FileStatusManager.getInstance(project).getStatus(file).getColor(); // not computed yet
        int style = preview ? SimpleTextAttributes.STYLE_ITALIC : SimpleTextAttributes.STYLE_PLAIN;
        Color waveColor = null;
        if (WolfTheProblemSolver.getInstance(project).isProblemFile(file)) {
            TextAttributes errors = scheme.getAttributes(CodeInsightColors.ERRORS_ATTRIBUTES);
            waveColor = errors != null ? errors.getEffectColor() : null;
            if (waveColor != null) style |= SimpleTextAttributes.STYLE_WAVED;
        }
        return new SimpleTextAttributes(null, color, waveColor, style);
    }

    /**
     * The name colour of a tab as in the tab bar: the VCS file status colour (e.g. blue for modified, green for
     * added), overridden by an {@link EditorTabColorProvider}. The providers may be slow (e.g. matching scopes), so
     * the panel calls this in the background.
     */
    static @Nullable Color foregroundColor(@NotNull Project project, @NotNull VirtualFile file) {
        Color color = FileStatusManager.getInstance(project).getStatus(file).getColor();
        EditorColorsScheme scheme = EditorColorsManager.getInstance().getSchemeForCurrentUITheme();
        for (EditorTabColorProvider provider : EditorTabColorProvider.EP_NAME.getExtensionList()) {
            ColorKey key = provider.getEditorTabForegroundColor(project, file);
            if (key != null) {
                Color providerColor = scheme.getColor(key);
                if (providerColor != null) color = providerColor;
                break;
            }
        }
        return color;
    }

    private void renderFile(ColoredTreeCellRenderer renderer, TabEntry entry) {
        if (entry == null || !(entry.file() instanceof VirtualFile file) || !file.isValid()) return;
        UISettings settings = UISettings.getInstance();
        // "Show file icon" and "Show full path on mouse hover" in the Editor Tabs settings.
        renderer.setIcon(settings.getShowFileIconInTabs() ? IconUtil.getIcon(file, Iconable.ICON_FLAG_READ_STATUS, project) : null);
        renderer.append(shortenedLabel != null ? shortenedLabel : entry.name(), tabTextAttributes(file, entry.preview()));
        renderer.setToolTipText(settings.getShowTabsTooltips() ? file.getPresentableUrl() : null);
    }
}
