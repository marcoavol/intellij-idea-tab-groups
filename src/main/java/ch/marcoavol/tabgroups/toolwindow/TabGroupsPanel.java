package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.TabGroupingListener;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettingsListener;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataSink;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ModuleRootEvent;
import com.intellij.openapi.roots.ModuleRootListener;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.openapi.vcs.FileStatusListener;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.newvfs.BulkFileListener;
import com.intellij.openapi.vfs.newvfs.events.VFileEvent;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.treeStructure.Tree;
import com.intellij.util.Alarm;
import com.intellij.util.messages.MessageBusConnection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.SwingUtilities;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Content of the Tab Groups tool window: a tree of all open editor tabs, grouped by the enabled rules.
 * It follows the current editor, and with "Enable preview tab" on, shows the preview tab in italics:
 * a single click selects a tab, a double click (or Enter) opens it for good.
 */
final class TabGroupsPanel extends SimpleToolWindowPanel implements Disposable {

    private static final int REFRESH_DELAY_MS = 100;
    /** Editing turns a preview tab into a regular one; give the IDE time to do that before refreshing. */
    private static final int REFRESH_AFTER_EDIT_DELAY_MS = 300;

    private final Project project;
    private final DefaultTreeModel model = new DefaultTreeModel(new DefaultMutableTreeNode());
    private final Tree tree = new Tree(model);
    private final Alarm refreshAlarm = new Alarm(this);
    /** Keys of group nodes the user collapsed; everything else is shown expanded. */
    private final Set<String> collapsedGroups = new HashSet<>();
    private boolean updating;

    TabGroupsPanel(@NotNull Project project) {
        super(true, true);
        this.project = project;

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.setCellRenderer(new TabGroupsCellRenderer(project));
        tree.getEmptyText().setText("Keine offenen Dateien");
        tree.addTreeExpansionListener(new ExpansionTracker());
        tree.addMouseListener(new ClickHandler());
        tree.addKeyListener(new KeyHandler());
        setContent(ScrollPaneFactory.createScrollPane(tree, true));

        subscribe();
        refresh();
    }

    private void subscribe() {
        MessageBusConnection connection = project.getMessageBus().connect(this);
        connection.subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER, new FileEditorManagerListener() {
            @Override
            public void fileOpened(@NotNull FileEditorManager source, @NotNull VirtualFile file) {
                scheduleRefresh(REFRESH_DELAY_MS);
            }

            @Override
            public void fileClosed(@NotNull FileEditorManager source, @NotNull VirtualFile file) {
                scheduleRefresh(REFRESH_DELAY_MS);
            }

            @Override
            public void selectionChanged(@NotNull FileEditorManagerEvent event) {
                scheduleRefresh(REFRESH_DELAY_MS);
            }
        });
        connection.subscribe(TabGroupingListener.TOPIC, () -> scheduleRefresh(0));
        connection.subscribe(ModuleRootListener.TOPIC, new ModuleRootListener() {
            @Override
            public void rootsChanged(@NotNull ModuleRootEvent event) {
                scheduleRefresh(REFRESH_DELAY_MS);
            }
        });
        connection.subscribe(FileStatusListener.TOPIC, new FileStatusListener() {
            @Override
            public void fileStatusesChanged() {
                tree.repaint();
            }

            @Override
            public void fileStatusChanged(@NotNull VirtualFile virtualFile) {
                tree.repaint();
            }
        });
        connection.subscribe(VirtualFileManager.VFS_CHANGES, new BulkFileListener() {
            @Override
            public void after(@NotNull List<? extends @NotNull VFileEvent> events) {
                scheduleRefresh(REFRESH_DELAY_MS); // renames and moves change names and groups
            }
        });
        connection.subscribe(UISettingsListener.TOPIC, settings -> scheduleRefresh(REFRESH_DELAY_MS));

        EditorFactory.getInstance().getEventMulticaster().addDocumentListener(new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent event) {
                scheduleRefresh(REFRESH_AFTER_EDIT_DELAY_MS);
            }
        }, this);
    }

    private void scheduleRefresh(int delayMs) {
        if (refreshAlarm.isDisposed()) return;
        refreshAlarm.cancelAllRequests();
        refreshAlarm.addRequest(this::refresh, delayMs);
    }

    private void refresh() {
        if (project.isDisposed()) return;
        List<TabEntry> entries = ReadAction.compute(() -> OpenTabs.collect(project));
        TabTreeNode root = TabTreeBuilder.build(entries, TabGroupingSettings.getInstance(project).getEnabledRules());

        updating = true;
        try {
            DefaultMutableTreeNode swingRoot = toSwing(root);
            model.setRoot(swingRoot);
            restoreExpansion(swingRoot);
            selectFile(OpenTabs.currentFile(project));
        } finally {
            updating = false;
        }
    }

    private static DefaultMutableTreeNode toSwing(TabTreeNode node) {
        DefaultMutableTreeNode swingNode = new DefaultMutableTreeNode(node, !node.getChildren().isEmpty());
        for (TabTreeNode child : node.getChildren()) swingNode.add(toSwing(child));
        return swingNode;
    }

    private void restoreExpansion(DefaultMutableTreeNode root) {
        Enumeration<javax.swing.tree.TreeNode> nodes = root.preorderEnumeration();
        while (nodes.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            if (node == root || node.isLeaf()) continue;
            TreePath path = new TreePath(node.getPath());
            if (!isCollapsedByUser(path)) tree.expandPath(path);
        }
    }

    private boolean isCollapsedByUser(TreePath path) {
        for (TreePath p = path; p != null && p.getPathCount() > 1; p = p.getParentPath()) {
            if (collapsedGroups.contains(groupKey(p))) return true;
        }
        return false;
    }

    /** Stable identity of a group across rebuilds: the labels of the path from the root. */
    private static String groupKey(TreePath path) {
        StringBuilder key = new StringBuilder();
        for (Object element : path.getPath()) {
            if (element instanceof DefaultMutableTreeNode node && node.getUserObject() instanceof TabTreeNode tabNode) {
                key.append(tabNode.getKind()).append(':').append(tabNode.getLabel()).append('/');
            }
        }
        return key.toString();
    }

    private void selectFile(@Nullable VirtualFile file) {
        if (file == null) {
            tree.clearSelection();
            return;
        }
        DefaultMutableTreeNode root = (DefaultMutableTreeNode) model.getRoot();
        Enumeration<javax.swing.tree.TreeNode> nodes = root.preorderEnumeration();
        while (nodes.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            TabEntry entry = entryOf(node);
            if (entry != null && file.equals(entry.file())) {
                TreePath path = new TreePath(node.getPath());
                tree.setSelectionPath(path);
                tree.scrollPathToVisible(path);
                return;
            }
        }
        tree.clearSelection();
    }

    private static @Nullable TabEntry entryOf(@Nullable Object node) {
        if (node instanceof DefaultMutableTreeNode treeNode && treeNode.getUserObject() instanceof TabTreeNode tabNode) {
            return tabNode.getEntry();
        }
        return null;
    }

    private @Nullable VirtualFile selectedFile() {
        TreePath path = tree.getSelectionPath();
        TabEntry entry = path != null ? entryOf(path.getLastPathComponent()) : null;
        return entry != null && entry.file() instanceof VirtualFile file ? file : null;
    }

    /** Single click: show the tab and keep focus in the tree. Double click / Enter: open for good and focus the editor. */
    private void open(@NotNull VirtualFile file, boolean permanently) {
        if (!file.isValid()) return;
        if (permanently) OpenTabs.keepOpen(project, file);
        FileEditorManager.getInstance(project).openFile(file, permanently);
        if (permanently) scheduleRefresh(0);
    }

    @Override
    public void uiDataSnapshot(@NotNull DataSink sink) {
        super.uiDataSnapshot(sink);
        VirtualFile file = selectedFile();
        if (file != null) {
            sink.set(CommonDataKeys.VIRTUAL_FILE, file);
            sink.set(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{file});
        }
    }

    @Override
    public void dispose() {
    }

    private final class ExpansionTracker implements TreeExpansionListener {
        @Override
        public void treeExpanded(TreeExpansionEvent event) {
            if (!updating) collapsedGroups.remove(groupKey(event.getPath()));
        }

        @Override
        public void treeCollapsed(TreeExpansionEvent event) {
            if (!updating) collapsedGroups.add(groupKey(event.getPath()));
        }
    }

    private final class ClickHandler extends MouseAdapter {
        @Override
        public void mouseClicked(MouseEvent e) {
            if (!SwingUtilities.isLeftMouseButton(e)) return;
            TreePath path = tree.getClosestPathForLocation(e.getX(), e.getY());
            java.awt.Rectangle bounds = path != null ? tree.getPathBounds(path) : null;
            if (bounds == null || !bounds.contains(e.getPoint())) return;
            TabEntry entry = entryOf(path.getLastPathComponent());
            if (entry == null || !(entry.file() instanceof VirtualFile file)) return;
            if (e.getClickCount() == 1) {
                open(file, false);
            } else if (e.getClickCount() == 2) {
                e.consume();
                open(file, true);
            }
        }
    }

    private final class KeyHandler extends KeyAdapter {
        @Override
        public void keyPressed(KeyEvent e) {
            if (e.getKeyCode() != KeyEvent.VK_ENTER) return;
            VirtualFile file = selectedFile();
            if (file != null) {
                e.consume();
                open(file, true);
            }
        }
    }
}
