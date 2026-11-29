package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.icons.AllIcons;
import com.intellij.ide.ui.UISettings;
import com.intellij.ui.IconManager;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.util.IconUtil;
import com.intellij.util.ui.EmptyIcon;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;

/**
 * The action icon at the right end of a row, like in the tab bar: a pin for pinned tabs and groups (click to unpin),
 * and for the others a close button on hover, which turns into the tab bar's round hovered close button when the
 * mouse is over it. All icons are the platform's own. Also where the icon sits, for the mouse handling.
 */
final class ActionIcons {

    /** Gap between the text and the action icon. */
    static final int LEFT_GAP = 6;
    /**
     * Space right of the action icon. The IDE's tree draws the selection {@link DefaultTreeUI#HORIZONTAL_SELECTION_OFFSET}
     * short of the right edge; the extra pixels keep the icon inside the selection like the × in an editor tab.
     */
    static final int RIGHT_GAP = DefaultTreeUI.HORIZONTAL_SELECTION_OFFSET + 4;

    private ActionIcons() {
    }

    /** Hit area of the action icon, measured from the right end of the renderer: [right - start, right - end). */
    static int areaStart() {
        return JBUI.scale(RIGHT_GAP) + EmptyIcon.ICON_16.getIconWidth();
    }

    static int areaEnd() {
        return JBUI.scale(RIGHT_GAP);
    }

    /**
     * Like the tab bar with <i>Mark modified</i> on (see the platform's {@code CloseTab}): a modified tab shows a dot in
     * place of the ×, a modified pinned tab a dot on its pin. On hover the × replaces the dot, so it can be closed.
     */
    static Icon forTab(@NotNull TabEntry entry, boolean hovered, boolean overAction) {
        boolean modified = UISettings.getInstance().getMarkModifiedTabsWithAsterisk() && OpenTabs.isModified(entry);
        if (entry.pinned()) {
            return modified
                    ? IconManager.getInstance().withIconBadge(AllIcons.Actions.PinTab, JBUI.CurrentTheme.IconBadge.INFORMATION)
                    : AllIcons.Actions.PinTab;
        }
        if (!showsCloseButton()) return EmptyIcon.ICON_16;
        if (hovered) return closeIcon(overAction);
        if (modified) return modifiedIcon();
        return EmptyIcon.ICON_16;
    }

    /** @param closable whether the group has closable tabs (see {@link #hasClosableTabs}) */
    static Icon forGroup(@NotNull TabTreeNode group, boolean closable, boolean hovered, boolean overAction) {
        if (group.isPinned()) return AllIcons.Actions.PinTab;
        if (hovered && showsCloseButton() && closable) return closeIcon(overAction);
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

    /** Whether closing the group would close anything, i.e. it has an unpinned tab outside pinned subgroups. */
    static boolean hasClosableTabs(@NotNull TabTreeNode group) {
        return !group.getClosableEntries().isEmpty();
    }

    /** The modified dot (13 px), centred in the space of the other icons (at the current scale). */
    private static Icon modifiedIcon() {
        return IconUtil.toSize(AllIcons.General.Modified,
                EmptyIcon.ICON_16.getIconWidth(), EmptyIcon.ICON_16.getIconHeight());
    }

    /** The ×, as the tab bar's round hovered close button while the mouse is over it. */
    private static Icon closeIcon(boolean overAction) {
        return overAction ? AllIcons.Actions.CloseHovered : AllIcons.Actions.Close;
    }
}
