package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingListener;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.DataManager;
import com.intellij.ide.actions.CloseAction;
import com.intellij.ide.ui.UISettingsListener;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.ActionPopupMenu;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.DataSink;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileEditor.FileDocumentManagerListener;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorTabPresentationUtil;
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
import com.intellij.problems.ProblemListener;
import com.intellij.ui.PopupHandler;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.hover.TreeHoverListener;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.ui.treeStructure.Tree;
import com.intellij.util.Alarm;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.intellij.util.messages.MessageBusConnection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.SwingUtilities;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.DefaultTreeSelectionModel;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Content of the Tab Groups tool window: a tree of all open editor tabs, grouped by editor window (with split
 * editors) and the enabled rules. It follows the current editor and replaces the tab bar:
 * <ul>
 *   <li>single click shows a tab, double click / Enter opens it for good (preview tabs become regular ones);</li>
 *   <li>middle click, the × on hover or Delete closes a tab; the pin icon unpins it;</li>
 *   <li>the × on hover or Delete closes all unpinned tabs of a group, except those of pinned subgroups;</li>
 *   <li>a pinned group shows a pin instead of the ×, which unpins it; a group is unpinned once its last tab closes;</li>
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
    private final Tree tree = new Tree(model) {
        /**
         * Clicks on the action icon (× or pin) are handled here and not passed on, so the tree neither selects
         * nor expands/collapses the row. The action runs on release, which also works if the mouse moved a bit.
         */
        @Override
        protected void processMouseEvent(MouseEvent e) {
            if (SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger() && actionIconPathAt(e) != null) {
                if (e.getID() == MouseEvent.MOUSE_RELEASED) runActionIcon(actionIconPathAt(e));
                if (e.getID() == MouseEvent.MOUSE_PRESSED || e.getID() == MouseEvent.MOUSE_RELEASED
                        || e.getID() == MouseEvent.MOUSE_CLICKED) {
                    e.consume();
                    return;
                }
            }
            // Like in the tab bar, a right or middle click must not select the row: the context menu acts on the
            // clicked node (see showPopup) and a middle click closes it.
            if (e.getID() == MouseEvent.MOUSE_PRESSED && !SwingUtilities.isLeftMouseButton(e)) {
                keepSelection = true;
                try {
                    super.processMouseEvent(e);
                } finally {
                    keepSelection = false;
                }
                return;
            }
            super.processMouseEvent(e);
        }

        /**
         * Rows get the background colours of the editor tabs (see {@link #updateFileColors}). Like the Project view's
         * tree, the tree is transparent so that the colours show. Whether a file has a colour is decided by the
         * colour providers, as for the tab bar.
         */
        @Override
        public boolean isFileColorsEnabled() {
            if (isOpaque()) setOpaque(false);
            return true;
        }

        @Override
        public @Nullable Color getFileColorFor(Object object) {
            return object instanceof TabTreeNode node ? fileColorOf(node) : null;
        }
    };
    private final Alarm refreshAlarm = new Alarm(this);
    /** Keys of group nodes the user collapsed; everything else is shown expanded. */
    private final Set<String> collapsedGroups = new HashSet<>();
    private boolean updating;
    /** Set while a right or middle mouse press is processed, so that it does not change the selection. */
    private boolean keepSelection;
    /** The node a context menu is being created for; it is the target of the menu's actions instead of the selection. */
    private @Nullable TreePath popupPath;
    /** Tree key of the current editor tab at the last refresh; the selection follows it only when it changes. */
    private @Nullable String lastCurrentTabKey;
    /**
     * Grouping rules and pin keys of all groups at the last refresh. A pinned group that was there and is gone with
     * the same rules has lost its last tab and is unpinned. Groups that never appeared (e.g. while tabs are still
     * being restored at startup) or vanished because the grouping changed keep their pin.
     */
    private @Nullable Set<GroupingRule> lastRules;
    private Set<String> lastPinKeys = Set.of();
    private int hoveredRow = -1;
    private boolean hoverOverAction;
    /** File colours of the open files (see {@link #updateFileColors}); files without a colour are missing. */
    private Map<VirtualFile, Color> fileColors = Map.of();

    TabGroupsPanel(@NotNull Project project) {
        super(true, true);
        this.project = project;

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setSelectionModel(new DefaultTreeSelectionModel() {
            @Override
            public void setSelectionPaths(TreePath[] paths) {
                if (!keepSelection) super.setSelectionPaths(paths);
            }

            @Override
            public void addSelectionPaths(TreePath[] paths) {
                if (!keepSelection) super.addSelectionPaths(paths);
            }
        });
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
        TreeHoverListener.DEFAULT.addTo(tree); // hover background on rows, like the tabs of the tab bar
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
        // Files with errors get a red wavy underline, like in the tab bar.
        connection.subscribe(ProblemListener.TOPIC, new ProblemListener() {
            @Override
            public void problemsAppeared(@NotNull VirtualFile file) {
                tree.repaint();
            }

            @Override
            public void problemsDisappeared(@NotNull VirtualFile file) {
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
        // Saving clears the "modified" dot; editing sets it (see the document listener below).
        connection.subscribe(FileDocumentManagerListener.TOPIC, new FileDocumentManagerListener() {
            @Override
            public void afterDocumentSaved(@NotNull com.intellij.openapi.editor.Document document) {
                scheduleRefresh(REFRESH_DELAY_MS);
            }

            @Override
            public void fileContentReloaded(@NotNull VirtualFile file, @NotNull com.intellij.openapi.editor.Document document) {
                scheduleRefresh(REFRESH_DELAY_MS);
            }
        });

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
        TabGroupingSettings settings = TabGroupingSettings.getInstance(project);
        Set<GroupingRule> rules = settings.getEnabledRules();
        TabTreeNode root = TabTreeBuilder.build(entries, rules, settings.getPinnedGroups());
        updateFileColors(entries);
        Set<String> pinKeys = root.getPinKeys();
        if (rules.equals(lastRules)) {
            Set<String> emptied = new HashSet<>(lastPinKeys);
            emptied.removeAll(pinKeys);
            emptied.retainAll(settings.getPinnedGroups());
            if (!emptied.isEmpty()) settings.unpinGroups(emptied); // nothing to rebuild: these groups are not shown
        }
        lastRules = rules;
        lastPinKeys = pinKeys;

        TreePath selected = tree.getSelectionPath();
        String selectedKey = selected != null ? groupKey(selected) : null;
        updating = true;
        try {
            DefaultMutableTreeNode swingRoot = toSwing(root);
            model.setRoot(swingRoot);
            restoreExpansion(swingRoot);
            restoreSelection(swingRoot, selectedKey);
        } finally {
            updating = false;
        }
    }

    /**
     * Computes the background colours of the open files from the same source as the editor tabs: the
     * {@code EditorTabColorProvider}s, which include the File Colors settings with <i>Use in Editor Tabs</i>
     * (e.g. green for "Tests", yellow for "Non-Project Files", in the current theme's shades). They are computed in
     * the background, as the Project view does, since matching the scopes may take a while; the tree is repainted
     * when they change.
     */
    private void updateFileColors(List<TabEntry> entries) {
        List<VirtualFile> files = entries.stream()
                .map(TabEntry::file)
                .filter(VirtualFile.class::isInstance)
                .map(VirtualFile.class::cast)
                .distinct()
                .toList();
        ReadAction.nonBlocking(() -> {
                    Map<VirtualFile, Color> colors = new HashMap<>();
                    for (VirtualFile file : files) {
                        if (!file.isValid()) continue;
                        Color color = EditorTabPresentationUtil.getEditorTabBackgroundColor(project, file);
                        if (color != null) colors.put(file, color);
                    }
                    return colors;
                })
                .coalesceBy(this, "fileColors")
                .expireWith(this)
                .finishOnUiThread(ModalityState.any(), colors -> {
                    if (colors.equals(fileColors)) return;
                    fileColors = colors;
                    tree.repaint();
                })
                .submit(AppExecutorUtil.getAppExecutorService());
    }

    /** The colour of a tab, or of a group whose tabs all have the same colour (e.g. a library or a test package). */
    private @Nullable Color fileColorOf(@NotNull TabTreeNode node) {
        Color common = null;
        for (TabEntry entry : node.getEntries()) {
            Color color = entry.file() instanceof VirtualFile file ? fileColors.get(file) : null;
            if (color == null || (common != null && !common.equals(color))) return null;
            common = color;
        }
        return common;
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

    /**
     * Stable identity of a node (group or tab) across rebuilds: the kinds and labels of the path from the root. A
     * module or directory group is identified by its editor window and its pin key, which holds its whole path, so it
     * keeps its state when "Flatten View" is switched or when it is compacted.
     */
    private static String groupKey(TreePath path) {
        TabTreeNode last = TabGroupsCellRenderer.nodeOf(path.getLastPathComponent());
        boolean byPinKey = last != null && last.getPinKey() != null;
        StringBuilder key = new StringBuilder();
        for (Object element : path.getPath()) {
            TabTreeNode node = TabGroupsCellRenderer.nodeOf(element);
            if (node == null || (byPinKey && node != last && node.getKind() != TabTreeNode.Kind.WINDOW)) continue;
            String id = node == last && byPinKey ? last.getPinKey() : node.getLabel();
            key.append(node.getKind()).append(':').append(id).append('/');
        }
        return key.toString();
    }

    /**
     * Follows the current editor tab when it changed since the last refresh; otherwise keeps what the user
     * selected in the tree (e.g. a group whose context menu is open), so a refresh does not steal the selection.
     */
    private void restoreSelection(DefaultMutableTreeNode root, @Nullable String previouslySelectedKey) {
        TreePath current = null;
        TreePath previous = null;
        Enumeration<TreeNode> nodes = root.preorderEnumeration();
        while (nodes.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            if (node == root) continue;
            TreePath path = new TreePath(node.getPath());
            TabEntry entry = entryOf(node);
            if (current == null && entry != null && OpenTabs.isCurrent(project, entry)) current = path;
            if (previous == null && previouslySelectedKey != null && previouslySelectedKey.equals(groupKey(path))) {
                previous = path;
            }
        }

        String currentKey = current != null ? groupKey(current) : null;
        boolean currentChanged = !java.util.Objects.equals(currentKey, lastCurrentTabKey);
        lastCurrentTabKey = currentKey;

        TreePath toSelect = currentChanged || previous == null ? current : previous;
        if (toSelect == null) {
            tree.clearSelection();
            return;
        }
        tree.setSelectionPath(toSelect);
        if (toSelect == current && currentChanged) tree.scrollPathToVisible(toSelect);
    }

    // ---- selection and data for actions ----

    private static @Nullable TabEntry entryOf(@Nullable Object node) {
        TabTreeNode tabNode = TabGroupsCellRenderer.nodeOf(node);
        return tabNode != null ? tabNode.getEntry() : null;
    }

    /** The node actions apply to: the one a context menu is opened for, otherwise the selected one. */
    private @Nullable TreePath targetPath() {
        return popupPath != null ? popupPath : tree.getSelectionPath();
    }

    private @Nullable TabTreeNode selectedNode() {
        TreePath path = targetPath();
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
            sink.set(TabGroupsDataKeys.SELECTED_GROUP, node);
            sink.set(TabGroupsDataKeys.SELECTED_GROUP_TABS, node.getEntries());
            sink.set(TabGroupsDataKeys.SELECTED_GROUP_PATH, selectedGroupPath());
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

    /** The nodes from the root down to the selected node. */
    private @NotNull List<TabTreeNode> selectedGroupPath() {
        TreePath path = targetPath();
        if (path == null) return List.of();
        List<TabTreeNode> nodes = new java.util.ArrayList<>();
        for (Object component : path.getPath()) {
            TabTreeNode node = TabGroupsCellRenderer.nodeOf(component);
            if (node != null) nodes.add(node);
        }
        return nodes;
    }

    /** The tabs (not subgroups) of the selected tab's parent node, in tree order. */
    private @NotNull List<TabEntry> selectedTabSiblings() {
        TreePath path = targetPath();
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
        for (TabEntry entry : group.getClosableEntries()) OpenTabs.close(entry);
        scheduleRefresh(0);
    }

    private void unpin(@NotNull TabEntry entry) {
        OpenTabs.setPinned(entry, false);
        scheduleRefresh(0);
    }

    /**
     * Shows the editor tab bar's own context menu for a tab (see {@link TabPopupGroup}); group nodes get
     * "Close Group". Like in the tab bar, neither the selection nor the current tab changes: the menu's data context
     * is taken for the clicked node.
     */
    private void showPopup(Component component, int x, int y) {
        TreePath path = rowPathAt(x, y);
        if (path == null) return;
        TabTreeNode node = TabGroupsCellRenderer.nodeOf(path.getLastPathComponent());
        if (node == null) return;

        ActionManager actionManager = ActionManager.getInstance();
        AnAction group;
        String place;
        if (node.getEntry() != null) {
            group = TabPopupGroup.forTabBarMenu();
            place = ActionPlaces.EDITOR_TAB_POPUP;
        } else {
            group = actionManager.getAction(GROUP_POPUP_MENU);
            place = ActionPlaces.TOOLWINDOW_POPUP;
        }
        if (!(group instanceof ActionGroup actionGroup)) return;

        // The data context is a snapshot of uiDataSnapshot, taken while popupPath points to the clicked node.
        DataContext dataContext;
        popupPath = path;
        try {
            dataContext = DataManager.getInstance().getDataContext(tree);
        } finally {
            popupPath = null;
        }
        ActionPopupMenu popupMenu = actionManager.createActionPopupMenu(place, actionGroup);
        popupMenu.setTargetComponent(tree);
        popupMenu.setDataContext(() -> dataContext);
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

    /** The path of the row under the mouse if the mouse is over that row's visible action icon, else null. */
    private @Nullable TreePath actionIconPathAt(@NotNull MouseEvent e) {
        int row = rowAtHeight(e.getY());
        TreePath path = row >= 0 ? tree.getPathForRow(row) : null;
        if (path == null || !isOverActionIcon(path, e.getX())) return null;
        TabTreeNode node = TabGroupsCellRenderer.nodeOf(path.getLastPathComponent());
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT) return null;
        return node.getEntry() != null || node.isPinned() || TabGroupsCellRenderer.hasClosableTabs(node) ? path : null;
    }

    /** Runs the action icon of a row: unpins a pinned tab or group, closes any other tab or the closable tabs of a group. */
    private void runActionIcon(@NotNull TreePath path) {
        TabTreeNode node = TabGroupsCellRenderer.nodeOf(path.getLastPathComponent());
        if (node == null) return;
        TabEntry entry = node.getEntry();
        if (entry != null) {
            if (entry.pinned()) unpin(entry); else close(entry);
        } else if (node.isPinned() && node.getPinKey() != null) {
            TabGroupingSettings.getInstance(project).setGroupPinned(node.getPinKey(), false);
        } else {
            closeGroup(node);
        }
    }

    /** The row at the given height, regardless of the horizontal position, or -1. */
    private int rowAtHeight(int y) {
        int row = tree.getClosestRowForLocation(0, y);
        Rectangle bounds = row >= 0 ? tree.getRowBounds(row) : null;
        return bounds != null && y >= bounds.y && y < bounds.y + bounds.height ? row : -1;
    }

    /**
     * Whether x is over the action icon (× or pin) of the row. The icon sits at the right end of the renderer.
     * The IDE's tree UI ({@link DefaultTreeUI}) stretches renderers to the visible width of the tree, so the icon
     * is at the right edge of the tool window; other tree UIs paint the renderer at its preferred width.
     */
    private boolean isOverActionIcon(@NotNull TreePath path, int x) {
        Rectangle bounds = tree.getPathBounds(path);
        if (bounds == null) return false;
        int right = bounds.x + bounds.width;
        if (tree.getUI() instanceof DefaultTreeUI) {
            Rectangle visible = tree.getVisibleRect();
            right = Math.max(right, visible.x + visible.width);
        }
        return x >= right - TabGroupsCellRenderer.actionAreaStart() && x < right - TabGroupsCellRenderer.actionAreaEnd();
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
            TabEntry entry = entryOf(path.getLastPathComponent());
            if (entry == null) return;

            if (SwingUtilities.isMiddleMouseButton(e)) {
                e.consume();
                close(entry);
            } else if (SwingUtilities.isLeftMouseButton(e)) {
                if (e.getClickCount() == 1) {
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
