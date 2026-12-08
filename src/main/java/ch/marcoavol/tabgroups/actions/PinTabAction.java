package ch.marcoavol.tabgroups.actions;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.project.DumbAware;
import org.jetbrains.annotations.NotNull;

/**
 * "Pin Tab" / "Unpin Tab" for the tab the tree's context menu is opened on. Replaces the tab bar's entry, which
 * outside the tab bar always pins the tab selected in the editor window.
 */
public final class PinTabAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        EditorComposite composite = compositeOf(e);
        e.getPresentation().setEnabledAndVisible(composite != null);
        if (composite != null) {
            e.getPresentation().setText(TabGroupsBundle.message(composite.isPinned()
                    ? "action.TabGroups.UnpinTab.text" : "action.TabGroups.PinTab.text"));
        }
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        EditorComposite composite = compositeOf(e);
        if (tab != null && composite != null) OpenTabs.setPinned(tab, !composite.isPinned());
    }

    private static EditorComposite compositeOf(@NotNull AnActionEvent e) {
        TabEntry tab = e.getData(TabGroupsDataKeys.SELECTED_TAB);
        return tab != null ? OpenTabs.compositeOf(tab) : null;
    }
}
