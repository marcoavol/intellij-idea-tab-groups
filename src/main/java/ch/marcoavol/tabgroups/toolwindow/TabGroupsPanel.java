package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingListener;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.GroupClosing;
import ch.marcoavol.tabgroups.tree.NodeKeys;
import ch.marcoavol.tabgroups.tree.PinCleanup;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabOrder;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.DataManager;
import com.intellij.ide.DeleteProvider;
import com.intellij.ide.actions.CloseAction;
import com.intellij.ide.ui.UISettings;
import com.intellij.ide.ui.UISettingsListener;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.ActionPopupMenu;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.DataSink;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.actionSystem.PlatformDataKeys;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileDocumentManagerListener;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorTabPresentationUtil;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.options.advanced.AdvancedSettings;
import com.intellij.openapi.options.advanced.AdvancedSettingsChangeListener;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ModuleRootEvent;
import com.intellij.openapi.roots.ModuleRootListener;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vcs.FileStatusListener;
import com.intellij.openapi.vcs.FileStatusManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.newvfs.BulkFileListener;
import com.intellij.openapi.vfs.newvfs.events.VFileEvent;
import com.intellij.openapi.vfs.newvfs.events.VFileMoveEvent;
import com.intellij.openapi.vfs.newvfs.events.VFilePropertyChangeEvent;
import com.intellij.pom.Navigatable;
import com.intellij.problems.ProblemListener;
import com.intellij.ui.PopupHandler;
import com.intellij.ui.PopupMenuListenerAdapter;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.TreeSpeedSearch;
import com.intellij.ui.hover.TreeHoverListener;
import com.intellij.ui.tree.ui.DefaultTreeUI;
import com.intellij.ui.treeStructure.Tree;
import com.intellij.util.Alarm;
import com.intellij.util.EditSourceOnDoubleClickHandler;
import com.intellij.util.EditSourceOnEnterKeyHandler;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.intellij.util.messages.MessageBusConnection;
import com.intellij.util.ui.tree.TreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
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
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
            TreePath actionPath = SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger() ? actionIconPathAt(e) : null;
            if (actionPath != null) {
                if (e.getID() == MouseEvent.MOUSE_RELEASED) runActionIcon(actionPath);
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
    private final TabGroupsCellRenderer renderer;
    private final Alarm refreshAlarm = new Alarm(this);
    private final PinCleanup pinCleanup = new PinCleanup();
    /** Refreshes when a preview tab is kept open outside the tree, which sends no event (see PreviewTabWatcher). */
    private final PreviewTabWatcher previewTabWatcher = new PreviewTabWatcher(() -> scheduleRefresh(0));
    /** Keys of group nodes the user collapsed; everything else is shown expanded. */
    private final Set<String> collapsedGroups = new HashSet<>();
    private boolean updating;
    /** Set while a right or middle mouse press is processed, so that it does not change the selection. */
    private boolean keepSelection;
    /** The node a context menu is being created for; it is the target of the menu's actions instead of the selection. */
    private @Nullable TreePath popupPath;
    /** Tree key of the current editor tab at the last refresh; the selection follows it only when it changes. */
    private @Nullable String lastCurrentTabKey;
    /** Set when a refresh was skipped because the tool window was hidden; it is done once the tree is shown. */
    private boolean refreshPending;
    /** Whether the mouse is over the action icon of the hovered row (see {@link TreeHoverListener#getHoveredRow}). */
    private boolean hoverOverAction;
    /** The tabs at the last refresh, their files and paths (see {@link #affectsOpenTab}) and whether one is a preview. */
    private List<TabEntry> lastEntries = List.of();
    private Set<VirtualFile> openFiles = Set.of();
    private Set<String> openPaths = Set.of();
    private boolean hasPreview;
    /** Background and name colours of the open files (see {@link #updateFileColors}); files without one are missing. */
    private FileColors colors = new FileColors(Map.of(), Map.of());
    /** Background colours of the groups; cleared when the tree or the colours change. */
    private final Map<TabTreeNode, Optional<Color>> groupColors = new IdentityHashMap<>();

    private record FileColors(Map<VirtualFile, Color> background, Map<VirtualFile, Color> foreground) {
    }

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
        renderer = new TabGroupsCellRenderer(project, () -> hoverOverAction, file -> colors.foreground().get(file));
        tree.setCellRenderer(renderer);
        tree.getEmptyText().setText(TabGroupsBundle.message("toolwindow.empty"));
        TreeHoverListener.DEFAULT.addTo(tree); // hovered row: hover background and the × of the row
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
        // Like the Project view: Enter and double click open a tab for good (see the Navigatable in uiDataSnapshot),
        // Delete closes (see the DeleteProvider), typing searches.
        EditSourceOnEnterKeyHandler.install(tree);
        EditSourceOnDoubleClickHandler.install(tree, null);
        TreeSpeedSearch.installOn(tree);
        JScrollPane scrollPane = ScrollPaneFactory.createScrollPane(tree, true);
        // Rows are at most as wide as the visible part of the tree (see TabGroupsCellRenderer.maxWidth), so they are
        // measured again when it gets wider or narrower.
        scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                TreeUtil.invalidateCacheAndRepaint(tree.getUI());
            }
        });
        setContent(scrollPane);
        // While the tool window is hidden, refreshes are skipped (see refresh); catch up once it is shown again.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing() && refreshPending) {
                scheduleRefresh(0);
            }
        });

        Disposer.register(this, previewTabWatcher);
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
        // The VCS status decides the name colour, which is computed in the background with the other colours.
        FileStatusManager.getInstance(project).addFileStatusListener(new FileStatusListener() {
            @Override
            public void fileStatusesChanged() {
                updateFileColors(lastEntries);
            }

            @Override
            public void fileStatusChanged(@NotNull VirtualFile virtualFile) {
                if (openFiles.contains(virtualFile)) updateFileColors(lastEntries);
            }
        }, this);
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
                // Renames and moves change names and groups; events about other files (e.g. a build) are ignored.
                if (events.stream().anyMatch(TabGroupsPanel.this::affectsOpenTab)) scheduleRefresh(REFRESH_DELAY_MS);
            }
        });
        connection.subscribe(UISettingsListener.TOPIC, settings -> scheduleRefresh(REFRESH_DELAY_MS));
        connection.subscribe(AdvancedSettingsChangeListener.TOPIC, new AdvancedSettingsChangeListener() {
            @Override
            public void advancedSettingChanged(@NotNull String id, @NotNull Object oldValue, @NotNull Object newValue) {
                if (KEEP_PINNED_TABS_FIRST.equals(id)) scheduleRefresh(REFRESH_DELAY_MS);
            }
        });
        // Saving clears the "modified" dot; editing sets it (see the document listener below). The renderer reads the
        // modified state when painting, so a repaint is enough.
        connection.subscribe(FileDocumentManagerListener.TOPIC, new FileDocumentManagerListener() {
            @Override
            public void afterDocumentSaved(@NotNull Document document) {
                repaintIfOpen(document);
            }

            @Override
            public void fileContentReloaded(@NotNull VirtualFile file, @NotNull Document document) {
                repaintIfOpen(document);
            }
        });

        // The multicaster reports the documents of the whole IDE; only those of open tabs matter here.
        EditorFactory.getInstance().getEventMulticaster().addDocumentListener(new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent event) {
                if (hasPreview) {
                    // Editing may turn the preview tab into a regular one, which changes the tree.
                    if (isOpen(event.getDocument())) scheduleRefresh(REFRESH_AFTER_EDIT_DELAY_MS);
                } else {
                    repaintIfOpen(event.getDocument());
                }
            }
        }, this);
    }

    private boolean isOpen(@NotNull Document document) {
        VirtualFile file = FileDocumentManager.getInstance().getFile(document);
        return file != null && openFiles.contains(file);
    }

    /** Repaints after the event, once the IDE has updated the file's modified state. */
    private void repaintIfOpen(@NotNull Document document) {
        if (isOpen(document)) SwingUtilities.invokeLater(tree::repaint);
    }

    /** Whether a file system event concerns an open tab: the file itself or a directory above it (rename, move, delete). */
    private boolean affectsOpenTab(@NotNull VFileEvent event) {
        VirtualFile file = event.getFile();
        if (file != null && openFiles.contains(file)) return true;
        List<String> paths = new ArrayList<>(2);
        paths.add(event.getPath());
        if (event instanceof VFileMoveEvent move) paths.add(move.getOldPath());
        if (event instanceof VFilePropertyChangeEvent change && change.isRename()) paths.add(change.getOldPath());
        for (String path : paths) {
            for (String openPath : openPaths) {
                if (openPath.equals(path) || openPath.startsWith(path + "/")) return true;
            }
        }
        return false;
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

    /** <i>Keep pinned tabs on the left</i> in Settings → Advanced Settings → Editor Tabs. */
    private static final String KEEP_PINNED_TABS_FIRST = "editor.keep.pinned.tabs.on.left";

    /** The order of the tabs within their group, after <i>Sort tabs alphabetically</i> and <i>Keep pinned tabs on the left</i>. */
    private static TabOrder tabOrder() {
        return new TabOrder(UISettings.getInstance().getSortTabsAlphabetically(),
                AdvancedSettings.getBoolean(KEEP_PINNED_TABS_FIRST));
    }

    /** Rebuilds the tree from the open tabs. Skipped while the tool window is hidden, and done once it is shown. */
    private void refresh() {
        if (project.isDisposed()) return;
        if (!isShowing()) {
            refreshPending = true;
            return;
        }
        refreshPending = false;
        List<TabEntry> entries = ReadAction.compute(() -> OpenTabs.collect(project));
        rememberOpenTabs(entries);
        TabGroupingSettings settings = TabGroupingSettings.getInstance(project);
        Set<GroupingRule> rules = settings.getEnabledRules();
        TabTreeNode root = TabTreeBuilder.build(entries, rules, settings.getPinnedGroups(), tabOrder());
        updateFileColors(entries);
        // The unpinned groups are not in the tree, so it needs no rebuild; the settings still announce the change.
        Set<String> emptied = pinCleanup.update(root, settings.getPinnedGroups());
        if (!emptied.isEmpty()) settings.unpinGroups(emptied);

        TreePath selected = tree.getSelectionPath();
        String selectedKey = selected != null ? keyOf(selected) : null;
        updating = true;
        try {
            DefaultMutableTreeNode swingRoot = toSwing(root);
            renderer.treeRebuilt();
            groupColors.clear();
            model.setRoot(swingRoot);
            restoreExpansion(swingRoot);
            restoreSelection(swingRoot, selectedKey);
        } finally {
            updating = false;
        }
    }

    private void rememberOpenTabs(@NotNull List<TabEntry> entries) {
        lastEntries = entries;
        Set<VirtualFile> files = new HashSet<>();
        Set<String> paths = new HashSet<>();
        for (TabEntry entry : entries) {
            if (entry.file() instanceof VirtualFile file) {
                files.add(file);
                paths.add(file.getPath());
            }
        }
        openFiles = files;
        openPaths = paths;
        hasPreview = entries.stream().anyMatch(TabEntry::preview);
        previewTabWatcher.watch(entries);
    }

    /**
     * Computes the background colours of the open files from the same source as the editor tabs: the
     * {@code EditorTabColorProvider}s, which include the File Colors settings with <i>Use in Editor Tabs</i>
     * (e.g. green for "Tests", yellow for "Non-Project Files", in the current theme's shades). They are computed in
     * the background, as the Project view does, since matching the scopes may take a while; the tree is repainted
     * when they change. The name colours (see {@link TabGroupsCellRenderer#foregroundColor}) are computed with them.
     */
    private void updateFileColors(List<TabEntry> entries) {
        List<VirtualFile> files = entries.stream()
                .map(TabEntry::file)
                .filter(VirtualFile.class::isInstance)
                .map(VirtualFile.class::cast)
                .distinct()
                .toList();
        ReadAction.nonBlocking(() -> {
                    Map<VirtualFile, Color> background = new HashMap<>();
                    Map<VirtualFile, Color> foreground = new HashMap<>();
                    for (VirtualFile file : files) {
                        if (!file.isValid()) continue;
                        Color color = EditorTabPresentationUtil.getEditorTabBackgroundColor(project, file);
                        if (color != null) background.put(file, color);
                        Color textColor = TabGroupsCellRenderer.foregroundColor(project, file);
                        if (textColor != null) foreground.put(file, textColor);
                    }
                    return new FileColors(background, foreground);
                })
                .coalesceBy(this, "fileColors")
                .expireWith(this)
                .finishOnUiThread(ModalityState.any(), newColors -> {
                    if (newColors.equals(colors)) return;
                    colors = newColors;
                    groupColors.clear();
                    tree.repaint();
                })
                .submit(AppExecutorUtil.getAppExecutorService());
    }

    /** The colour of a tab, or of a group whose tabs all have the same colour (e.g. a library or a test package). */
    private @Nullable Color fileColorOf(@NotNull TabTreeNode node) {
        if (node.getEntry() != null) return backgroundOf(node.getEntry());
        return groupColors.computeIfAbsent(node, group -> Optional.ofNullable(commonColor(group))).orElse(null);
    }

    private @Nullable Color backgroundOf(@NotNull TabEntry entry) {
        return entry.file() instanceof VirtualFile file ? colors.background().get(file) : null;
    }

    private @Nullable Color commonColor(@NotNull TabTreeNode group) {
        Color common = null;
        for (TabEntry entry : group.getEntries()) {
            Color color = backgroundOf(entry);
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
            if (collapsedGroups.contains(keyOf(p))) return true;
        }
        return false;
    }

    /** Stable identity of a node (group or tab) across rebuilds (see {@link NodeKeys}). */
    private static String keyOf(TreePath path) {
        return NodeKeys.of(nodesOf(path));
    }

    /** The nodes of a tree path, from the root down. */
    private static @NotNull List<TabTreeNode> nodesOf(@NotNull TreePath path) {
        List<TabTreeNode> nodes = new ArrayList<>();
        for (Object component : path.getPath()) {
            TabTreeNode node = TabGroupsCellRenderer.nodeOf(component);
            if (node != null) nodes.add(node);
        }
        return nodes;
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
            if (previous == null && previouslySelectedKey != null && previouslySelectedKey.equals(keyOf(path))) {
                previous = path;
            }
        }

        String currentKey = current != null ? keyOf(current) : null;
        boolean currentChanged = !Objects.equals(currentKey, lastCurrentTabKey);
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

        sink.set(PlatformDataKeys.DELETE_ELEMENT_PROVIDER, new CloseProvider(node));
        TabEntry entry = node.getEntry();
        if (entry == null) {
            sink.set(TabGroupsDataKeys.SELECTED_GROUP, node);
            sink.set(TabGroupsDataKeys.SELECTED_GROUP_PATH, selectedGroupPath());
            // The platform's "Close" (CloseContent, e.g. Cmd+W) closes the group, as it closes a tab in the tab bar.
            sink.set(CloseAction.CloseTarget.KEY, () -> closeGroup(node));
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
        sink.set(CloseAction.CloseTarget.KEY, () -> {
            OpenTabs.close(entry);
            scheduleRefresh(0);
        });
    }

    /** Opens a tab for good, for Enter and double click; the platform decides whether the editor gets the focus. */
    private final class TabNavigatable implements Navigatable {
        private final TabEntry entry;

        TabNavigatable(@NotNull TabEntry entry) {
            this.entry = entry;
        }

        @Override
        public void navigate(boolean requestFocus) {
            open(entry, requestFocus);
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
            if (node.getEntry() != null) close(node.getEntry()); else closeGroup(node);
        }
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
        TabTreeNode parentNode = parent != null ? TabGroupsCellRenderer.nodeOf(parent.getLastPathComponent()) : null;
        if (parentNode == null) return List.of();
        return parentNode.getChildren().stream()
                .map(TabTreeNode::getEntry)
                .filter(Objects::nonNull)
                .toList();
    }

    // ---- interaction ----

    /** Single click: show the tab and keep the focus in the tree. */
    private void show(@NotNull TabEntry entry) {
        OpenTabs.select(entry, false);
    }

    /** Double click / Enter: open the tab for good (a preview tab becomes a regular one), optionally focusing the editor. */
    private void open(@NotNull TabEntry entry, boolean focusEditor) {
        OpenTabs.keepOpen(entry);
        OpenTabs.select(entry, focusEditor);
        scheduleRefresh(0);
    }

    private void close(@NotNull TabEntry entry) {
        OpenTabs.close(entry);
        scheduleRefresh(0);
    }

    private void closeGroup(@NotNull TabTreeNode group) {
        GroupClosing.group(group).forEach(OpenTabs::close);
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
        // Across the full width of the row, like the hover highlight (TreeHoverListener) and the selection.
        TreePath path = TreeUtil.getPathForLocation(tree, x, y);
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
        popupMenu.getComponent().addPopupMenuListener(new PopupMenuListenerAdapter() {
            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                scheduleRefresh(REFRESH_AFTER_EDIT_DELAY_MS);
            }
        });
    }

    /** The path of the row under the mouse if the mouse is over that row's visible action icon, else null. */
    private @Nullable TreePath actionIconPathAt(@NotNull MouseEvent e) {
        // The row at the mouse's height, regardless of the horizontal position.
        TreePath path = TreeUtil.getPathForLocation(tree, e.getX(), e.getY());
        if (path == null || !isOverActionIcon(path, e.getX())) return null;
        TabTreeNode node = TabGroupsCellRenderer.nodeOf(path.getLastPathComponent());
        if (node == null || node.getKind() == TabTreeNode.Kind.ROOT) return null;
        TabEntry entry = node.getEntry();
        boolean closeButton = TabGroupsCellRenderer.showsCloseButton();
        if (entry != null) return entry.pinned() || closeButton ? path : null;
        return node.isPinned() || closeButton && TabGroupsCellRenderer.hasClosableTabs(node) ? path : null;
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

    private void setHoverOverAction(boolean overAction) {
        if (overAction == hoverOverAction) return;
        hoverOverAction = overAction;
        tree.repaint();
    }

    @Override
    public void dispose() {
    }

    private final class ExpansionTracker implements TreeExpansionListener {
        @Override
        public void treeExpanded(TreeExpansionEvent event) {
            if (!updating) collapsedGroups.remove(keyOf(event.getPath()));
        }

        @Override
        public void treeCollapsed(TreeExpansionEvent event) {
            if (!updating) collapsedGroups.add(keyOf(event.getPath()));
        }
    }

    private final class MouseHandler extends MouseAdapter {
        @Override
        public void mouseClicked(MouseEvent e) {
            TreePath path = TreeUtil.getPathForLocation(tree, e.getX(), e.getY());
            if (path == null) return;
            TabEntry entry = entryOf(path.getLastPathComponent());
            if (entry == null) return;

            if (SwingUtilities.isMiddleMouseButton(e)) {
                e.consume();
                close(entry);
            } else if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) {
                show(entry); // double click: see EditSourceOnDoubleClickHandler
            }
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            // The hovered row itself is tracked by TreeHoverListener across the full width of the tree, so the ×
            // stays visible while moving to it; only whether the mouse is over the × is tracked here.
            TreePath path = TreeUtil.getPathForLocation(tree, e.getX(), e.getY());
            setHoverOverAction(path != null && isOverActionIcon(path, e.getX()));
        }

        @Override
        public void mouseExited(MouseEvent e) {
            setHoverOverAction(false);
        }
    }
}
