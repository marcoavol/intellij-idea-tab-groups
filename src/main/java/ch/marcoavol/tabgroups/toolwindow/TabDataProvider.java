package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.GroupClosing;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.DataManager;
import com.intellij.ide.DeleteProvider;
import com.intellij.ide.actions.CloseAction;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.DataSink;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.actionSystem.PlatformDataKeys;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.pom.Navigatable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.JTree;
import javax.swing.tree.TreePath;
import java.util.List;
import java.util.Objects;

import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.nodeOf;
import static ch.marcoavol.tabgroups.toolwindow.TreeNodes.nodesOf;

/**
 * The data for actions on the selected node, or on the node a context menu is opened for. For a tab it is the same
 * data as the editor tab bar provides for its context menu (see {@code EditorTabbedContainer.uiDataSnapshot}), so
 * that the platform's tab actions work here as well.
 */
final class TabDataProvider {

    private final Project project;
    private final JTree tree;
    private final TabCommands commands;
    /** The node a context menu is being created for; it is the target of the menu's actions instead of the selection. */
    private @Nullable TreePath popupPath;

    TabDataProvider(@NotNull Project project, @NotNull JTree tree, @NotNull TabCommands commands) {
        this.project = project;
        this.tree = tree;
        this.commands = commands;
    }

    /** The data context of the tree with {@code path} as the target instead of the selection, e.g. for a context menu. */
    @NotNull DataContext dataContextFor(@NotNull TreePath path) {
        // The data context is a snapshot of uiDataSnapshot, taken while popupPath points to the node.
        popupPath = path;
        try {
            return DataManager.getInstance().getDataContext(tree);
        } finally {
            popupPath = null;
        }
    }

    /** The node actions apply to: the one a context menu is opened for, otherwise the selected one. */
    private @Nullable TreePath targetPath() {
        return popupPath != null ? popupPath : tree.getSelectionPath();
    }

    private @Nullable TabTreeNode selectedNode() {
        TreePath path = targetPath();
        return path != null ? nodeOf(path.getLastPathComponent()) : null;
    }

    void uiDataSnapshot(@NotNull DataSink sink) {
        TabTreeNode node = selectedNode();
        if (node == null) return;

        sink.set(PlatformDataKeys.DELETE_ELEMENT_PROVIDER, new CloseProvider(node));
        sink.set(TabGroupsDataKeys.REFRESH, commands::refresh);
        TabEntry entry = node.getEntry();
        if (entry == null) {
            sink.set(TabGroupsDataKeys.SELECTED_GROUP, node);
            sink.set(TabGroupsDataKeys.SELECTED_GROUP_PATH, selectedGroupPath());
            // The platform's "Close" (CloseContent, e.g. Cmd+W) closes the group, as it closes a tab in the tab bar.
            sink.set(CloseAction.CloseTarget.KEY, () -> commands.closeGroup(node));
            return;
        }
        sink.set(TabGroupsDataKeys.SELECTED_TAB, entry);
        Navigatable navigatable = new TabNavigatable(entry);
        sink.set(CommonDataKeys.NAVIGATABLE, navigatable);
        sink.set(CommonDataKeys.NAVIGATABLE_ARRAY, new Navigatable[]{navigatable});
        sink.set(TabGroupsDataKeys.SELECTED_TAB_SIBLINGS, selectedTabSiblings());
        if (!(entry.window() instanceof EditorWindow window) || !(entry.file() instanceof VirtualFile file)) return;
        sink.set(CommonDataKeys.PROJECT, project);
        sink.set(EditorWindow.DATA_KEY, window);
        sink.set(CommonDataKeys.VIRTUAL_FILE, file);
        sink.set(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{file});
        EditorComposite composite = OpenTabs.compositeOf(entry);
        if (composite != null && composite.getSelectedEditor() != null) {
            sink.set(PlatformCoreDataKeys.FILE_EDITOR, composite.getSelectedEditor());
        }
        sink.set(CloseAction.CloseTarget.KEY, () -> commands.close(entry));
    }

    /** The nodes from the root down to the selected node. */
    private @NotNull List<TabTreeNode> selectedGroupPath() {
        TreePath path = targetPath();
        return path != null ? nodesOf(path) : List.of();
    }

    /** The tabs (not subgroups) of the selected tab's parent node, in tree order. */
    private @NotNull List<TabEntry> selectedTabSiblings() {
        TreePath path = targetPath();
        TreePath parent = path != null ? path.getParentPath() : null;
        TabTreeNode parentNode = parent != null ? nodeOf(parent.getLastPathComponent()) : null;
        if (parentNode == null) return List.of();
        return parentNode.getChildren().stream()
                .map(TabTreeNode::getEntry)
                .filter(Objects::nonNull)
                .toList();
    }

    /** Opens a tab for good, for Enter and double click; the platform decides whether the editor gets the focus. */
    private final class TabNavigatable implements Navigatable {
        private final TabEntry entry;

        TabNavigatable(@NotNull TabEntry entry) {
            this.entry = entry;
        }

        @Override
        public void navigate(boolean requestFocus) {
            commands.open(entry, requestFocus);
        }

        @Override
        public boolean canNavigate() {
            return true;
        }

        @Override
        public boolean canNavigateToSource() {
            return true;
        }
    }

    /** "Delete" (from the keymap) closes the tab, or the closable tabs of a group. */
    private final class CloseProvider implements DeleteProvider {
        private final TabTreeNode node;

        CloseProvider(@NotNull TabTreeNode node) {
            this.node = node;
        }

        @Override
        public @NotNull ActionUpdateThread getActionUpdateThread() {
            return ActionUpdateThread.EDT;
        }

        @Override
        public boolean canDeleteElement(@NotNull DataContext dataContext) {
            return node.getEntry() != null || !GroupClosing.group(node).isEmpty();
        }

        @Override
        public void deleteElement(@NotNull DataContext dataContext) {
            if (node.getEntry() != null) commands.close(node.getEntry()); else commands.closeGroup(node);
        }
    }
}
