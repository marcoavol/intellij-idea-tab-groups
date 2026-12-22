package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.actionSystem.ActionPromoter;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * "Pin Active Tab / Group" in the keymap: pins or unpins the tab or the module or directory group selected in the
 * tree, or the one the context menu is opened on, where it is called "Pin Tab", "Pin Group" etc.
 * <ul>
 *   <li>For tabs, it replaces the tab bar's entry, which outside the tab bar always pins the tab selected in the
 *   editor window.</li>
 *   <li>A pinned group comes first among its sibling groups and is skipped when a parent group is closed. It does not
 *   change the pinned state of its tabs, and it is unpinned once its last tab is closed.</li>
 * </ul>
 * It has the shortcut of the IDE's "Pin Active Tab", which is enabled in the tree too, and goes before it there.
 */
public final class PinAction extends AnAction implements DumbAware, ActionPromoter {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        String textKey = textKey(e);
        e.getPresentation().setEnabledAndVisible(textKey != null);
        if (textKey != null) e.getPresentation().setText(TabGroupsBundle.message(textKey));
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        EditorComposite composite = compositeOf(e);
        if (tab != null && composite != null) {
            OpenTabs.setPinned(tab, !composite.isPinned());
            Runnable refresh = e.getData(TabGroupsDataKeys.REFRESH);
            if (refresh != null) refresh.run();
            return;
        }
        Project project = e.getProject();
        TabTreeNode group = pinnableGroupOf(e);
        if (project == null || group == null) return;
        TabGroupingSettings.getInstance(project).setGroupPinned(group.getPinKey(), !group.isPinned());
    }

    /** Before the IDE's action with the same shortcut. Outside the tree this one is disabled, so the IDE's runs. */
    @Override
    public @NotNull List<AnAction> promote(@NotNull List<? extends AnAction> actions, @NotNull DataContext context) {
        return List.of(this);
    }

    /** The menu text for the selected tab or group; {@code null} if there is nothing to pin. */
    private static @Nullable String textKey(@NotNull AnActionEvent e) {
        EditorComposite composite = compositeOf(e);
        if (composite != null) {
            return composite.isPinned() ? "action.TabGroups.UnpinTab.text" : "action.TabGroups.PinTab.text";
        }
        TabTreeNode group = pinnableGroupOf(e);
        if (group == null) return null;
        return group.isPinned() ? "action.TabGroups.UnpinGroup.text" : "action.TabGroups.PinGroup.text";
    }

    private static @Nullable EditorComposite compositeOf(@NotNull AnActionEvent e) {
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        return tab != null ? OpenTabs.compositeOf(tab) : null;
    }

    private static @Nullable TabTreeNode pinnableGroupOf(@NotNull AnActionEvent e) {
        TabTreeNode group = e.getData(TabGroupsDataKeys.SELECTED_GROUP);
        return e.getProject() != null && group != null && group.getPinKey() != null ? group : null;
    }
}
