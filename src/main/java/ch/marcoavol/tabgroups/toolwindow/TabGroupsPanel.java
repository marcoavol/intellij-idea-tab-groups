package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.TabGroupingListener;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.actions.CloseAction;
import com.intellij.ide.ui.UISettingsListener;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.ActionPopupMenu;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataSink;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ModuleRootEvent;
import com.intellij.openapi.roots.ModuleRootListener;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.openapi.vcs.FileStatusListener;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.newvfs.BulkFileListener;
import com.intellij.openapi.vfs.newvfs.events.VFileEvent;
import com.intellij.ui.PopupHandler;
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
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Content of the Tab Groups tool window: a tree of all open editor tabs, grouped by editor window (with split
 * editors) and the enabled rules. It follows the current editor and replaces the tab bar:
 * <ul>
 *   <li>single click shows a tab, double click / Enter opens it for good (preview tabs become regular ones);</li>
 *   <li>middle click, the × on hover or Delete closes a tab; the pin icon unpins it;</li>
 *   <li>the × on hover or Delete closes all unpinned tabs of a group;</li>
 *   <li>the context menu of a tab is the editor tab bar's own menu, so it offers the same actions.</li>
 * </ul>
 */
final class TabGroupsPanel extends SimpleToolWindowPanel implements Disposable {

    private static final int REFRESH_DELAY_MS = 100;
    /** Editing turns a preview tab into a regular one; give the IDE time to do that before refreshing. */
    private static final int REFRESH_AFTER_EDIT_DELAY_MS = 300;
    private static final String GROUP_POPUP_MENU = "TabGroups.GroupPopupMenu";

    private final Project project;
    private final DefaultTreeModel model = new DefaultTreeModel(new DefaultMutableTreeNode());
    private final Tree tree = new Tree(model);
    private final Alarm refreshAlarm = new Alarm(this);
    /** Keys of group nodes the user collapsed; everything else is shown expanded. */
    private final Set<String> collapsedGroups = new HashSet<>();
    private boolean updating;
    private int hoveredRow = -1;
    private boolean hoverOverAction;

    TabGroupsPanel(@NotNull Project project) {
        super(true, true);
        this.project = project;

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.setCellRenderer(new TabGroupsCellRenderer(project, new TabGroupsCellRenderer.HoverState() {
            @Override
            public int hoveredRow() {
                return hoveredRow;
            }

            @Override
            public boolean isOverAction() {
                return hoverOverAction;
            }
        }));
        tree.getEmptyText().setText("No open files");
        tree.addTreeExpansionListener(new ExpansionTracker());
        MouseHandler mouseHandler = new MouseHandler();
        tree.addMouseListener(mouseHandler);
        tree.addMouseMotionListener(mouseHandler);
        tree.addMouseListener(new PopupHandler() {
            @Override
            public void invokePopup(Component component, int x, int y) {
                showPopup(component, x, y);
            }
        });
        tree.addKeyListener(new KeyHandler());
        setContent(ScrollPaneFactory.createScrollPane(tree, true));

        subscribe();
        refresh();
    }

    // ---- keeping the tree up to date ----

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

    /**
     * Refreshes after a delay. Pinning and splitting send no event of their own, so actions run from the tree
     * also refresh it afterwards.
     */
    void scheduleRefresh(int delayMs) {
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
            selectCurrentTab();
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
        Enumeration<TreeNode> nodes = root.preorderEnumeration();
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
            TabTreeNode node = TabGroupsCellRenderer.nodeOf(element);
            if (node != null) key.append(node.getKind()).append(':').append(node.getLabel()).append('/');
        }
        return key.toString();
    }

    private void selectCurrentTab() {
        DefaultMutableTreeNode root = (DefaultMutableTreeNode) model.getRoot();
        Enumeration<TreeNode> nodes = root.preorderEnumeration();
        while (nodes.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            TabEntry entry = entryOf(node);
            if (entry != null && OpenTabs.isCurrent(project, entry)) {
                TreePath path = new TreePath(node.getPath());
                tree.setSelectionPath(path);
                tree.scrollPathToVisible(path);
                return;
            }
        }
        tree.clearSelection();
    }

    // ---- selection and data for actions ----

    private static @Nullable TabEntry entryOf(@Nullable Object node) {
        TabTreeNode tabNode = TabGroupsCellRenderer.nodeOf(node);
        return tabNode != null ? tabNode.getEntry() : null;
    }

    private @Nullable TabTreeNode selectedNode() {
        TreePath path = tree.getSelectionPath();
        return path != null ? TabGroupsCellRenderer.nodeOf(path.getLastPathComponent()) : null;
    }

    /**
     * For a selected tab, provides the same data as the editor tab bar does for its context menu
     * (see {@code EditorTabbedContainer.uiDataSnapshot}), so that the platform's tab actions work here as well.
     */
    @Override
    public void uiDataSnapshot(@NotNull DataSink sink) {
        super.uiDataSnapshot(sink);
        TabTreeNode node = selectedNode();
        if (node == null) return;

        TabEntry entry = node.getEntry();
        if (entry == null) {
            sink.set(TabGroupsDataKeys.SELECTED_GROUP_TABS, node.getEntries());
            return;
        }
        sink.set(TabGroupsDataKeys.SELECTED_TAB, entry);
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
        sink.set(CloseAction.CloseTarget.KEY, () -> {
            OpenTabs.close(entry);
            scheduleRefresh(0);
        });
    }

    /** The tabs (not subgroups) of the selected tab's parent node, in tree order. */
    private @NotNull List<TabEntry> selectedTabSiblings() {
        TreePath path = tree.getSelectionPath();
        TreePath parent = path != null ? path.getParentPath() : null;
        TabTreeNode parentNode = parent != null ? TabGroupsCellRenderer.nodeOf(parent.getLastPathComponent()) : null;
        if (parentNode == null) return List.of();
        return parentNode.getChildren().stream()
                .map(TabTreeNode::getEntry)
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    // ---- interaction ----

    /** Single click: show the tab and keep focus in the tree. Double click / Enter: open for good and focus the editor. */
    private void open(@NotNull TabEntry entry, boolean permanently) {
        if (permanently) OpenTabs.keepOpen(entry);
        OpenTabs.select(entry, permanently);
        if (permanently) scheduleRefresh(0);
    }

    private void close(@NotNull TabEntry entry) {
        OpenTabs.close(entry);
        scheduleRefresh(0);
    }

    private void closeGroup(@NotNull TabTreeNode group) {
        for (TabEntry entry : group.getEntries()) {
            if (!entry.pinned()) OpenTabs.close(entry);
        }
        scheduleRefresh(0);
    }

    private void unpin(@NotNull TabEntry entry) {
        OpenTabs.setPinned(entry, false);
        scheduleRefresh(0);
    }

    /**
     * Shows the editor tab bar's own context menu for a tab (see {@link TabPopupGroup}), after selecting that tab
     * in its window like a right-click in the tab bar does. Group nodes get "Close Group".
     */
    private void showPopup(Component component, int x, int y) {
        TreePath path = rowPathAt(x, y);
        if (path == null) return;
        tree.setSelectionPath(path);
        TabTreeNode node = TabGroupsCellRenderer.nodeOf(path.getLastPathComponent());
        if (node == null) return;

        ActionManager actionManager = ActionManager.getInstance();
        AnAction group;
        String place;
        if (node.getEntry() != null) {
            OpenTabs.select(node.getEntry(), false);
            group = TabPopupGroup.forTabBarMenu();
            place = ActionPlaces.EDITOR_TAB_POPUP;
        } else {
            group = actionManager.getAction(GROUP_POPUP_MENU);
            place = ActionPlaces.TOOLWINDOW_POPUP;
        }
        if (!(group instanceof ActionGroup actionGroup)) return;

        ActionPopupMenu popupMenu = actionManager.createActionPopupMenu(place, actionGroup);
        popupMenu.setTargetComponent(tree);
        popupMenu.getComponent().show(component, x, y);
        // Pin, split, move etc. send no event the tree listens to; refresh once the menu has done its work.
        popupMenu.getComponent().addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
            }

            @Override
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
                scheduleRefresh(REFRESH_AFTER_EDIT_DELAY_MS);
            }

            @Override
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {
            }
        });
    }

    /** The path of the row at the point, only if the point is on the row's content. */
    private @Nullable TreePath rowPathAt(int x, int y) {
        TreePath path = tree.getClosestPathForLocation(x, y);
        Rectangle bounds = path != null ? tree.getPathBounds(path) : null;
        return bounds != null && bounds.contains(x, y) ? path : null;
    }

    /** The row at the given height, regardless of the horizontal position, or -1. */
    private int rowAtHeight(int y) {
        int row = tree.getClosestRowForLocation(0, y);
        Rectangle bounds = row >= 0 ? tree.getRowBounds(row) : null;
        return bounds != null && y >= bounds.y && y < bounds.y + bounds.height ? row : -1;
    }

    private boolean isOverActionIcon(@NotNull TreePath path, int x) {
        Rectangle bounds = tree.getPathBounds(path);
        return bounds != null && x >= bounds.x + bounds.width - TabGroupsCellRenderer.ACTION_AREA_WIDTH
                && x < bounds.x + bounds.width;
    }

    private void setHover(int row, boolean overAction) {
        if (row == hoveredRow && overAction == hoverOverAction) return;
        hoveredRow = row;
        hoverOverAction = overAction;
        tree.repaint();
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

    private final class MouseHandler extends MouseAdapter {
        @Override
        public void mouseClicked(MouseEvent e) {
            TreePath path = rowPathAt(e.getX(), e.getY());
            if (path == null) return;
            TabTreeNode node = TabGroupsCellRenderer.nodeOf(path.getLastPathComponent());
            if (node == null) return;
            TabEntry entry = node.getEntry();
            if (entry == null) {
                if (SwingUtilities.isLeftMouseButton(e) && isOverActionIcon(path, e.getX())
                        && TabGroupsCellRenderer.hasClosableTabs(node)) {
                    e.consume();
                    closeGroup(node);
                }
                return;
            }

            if (SwingUtilities.isMiddleMouseButton(e)) {
                e.consume();
                close(entry);
            } else if (SwingUtilities.isLeftMouseButton(e)) {
                if (isOverActionIcon(path, e.getX())) {
                    e.consume();
                    if (entry.pinned()) unpin(entry); else close(entry);
                } else if (e.getClickCount() == 1) {
                    open(entry, false);
                } else if (e.getClickCount() == 2) {
                    e.consume();
                    open(entry, true);
                }
            }
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            // Hover is tracked per row across the full width of the tree, so the × stays visible while moving to it.
            int row = rowAtHeight(e.getY());
            TreePath path = row >= 0 ? tree.getPathForRow(row) : null;
            if (path == null || TabGroupsCellRenderer.nodeOf(path.getLastPathComponent()) == null) {
                setHover(-1, false);
            } else {
                setHover(row, isOverActionIcon(path, e.getX()));
            }
        }

        @Override
        public void mouseExited(MouseEvent e) {
            setHover(-1, false);
        }
    }

    private final class KeyHandler extends KeyAdapter {
        @Override
        public void keyPressed(KeyEvent e) {
            TabTreeNode node = selectedNode();
            if (node == null) return;
            switch (e.getKeyCode()) {
                case KeyEvent.VK_ENTER -> {
                    if (node.getEntry() != null) {
                        e.consume();
                        open(node.getEntry(), true);
                    }
                }
                case KeyEvent.VK_DELETE, KeyEvent.VK_BACK_SPACE -> {
                    e.consume();
                    if (node.getEntry() != null) close(node.getEntry()); else closeGroup(node);
                }
                default -> { }
            }
        }
    }
}
