package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.settings.EditorTabOption;
import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.OrderSettings;
import ch.marcoavol.tabgroups.settings.Sorting;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.tree.GroupOrder;
import ch.marcoavol.tabgroups.tree.PinCleanup;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabOrder;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.DataSink;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.options.advanced.AdvancedSettings;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.openapi.util.Computable;
import com.intellij.openapi.util.Disposer;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.TreeSpeedSearch;
import com.intellij.ui.hover.TreeHoverListener;
import com.intellij.util.Alarm;
import com.intellij.util.EditSourceOnDoubleClickHandler;
import com.intellij.util.EditSourceOnEnterKeyHandler;
import org.jetbrains.annotations.NotNull;

import javax.swing.JScrollPane;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import java.awt.event.HierarchyEvent;
import java.util.List;
import java.util.Set;

/**
 * Content of the Tab Groups tool window: a tree of all open editor tabs, grouped by editor window (with split
 * editors) and the enabled rules. It follows the current editor and replaces the tab bar:
 * <ul>
 *   <li>single click shows a tab, double click / Enter opens it for good (preview tabs become regular ones);</li>
 *   <li>middle click, the × on hover or Delete closes a tab; the pin icon unpins it;</li>
 *   <li>the × on hover or Delete closes all unpinned tabs of a group, except those of pinned subgroups;</li>
 *   <li>a pinned group shows a pin instead of the ×, which unpins it; a group is unpinned once its last tab closes;</li>
 *   <li>the context menu of a tab is the editor tab bar's own menu, so it offers the same actions;</li>
 *   <li>tabs are sorted by drag and drop within their group, and tabs and groups are dragged to another editor
 *   window (see {@link TabDragAndDrop}).</li>
 * </ul>
 * This class puts the parts together and rebuilds the tree: {@link TabGroupsEvents} decides when,
 * {@link TreeState} keeps expansion and selection, {@link FileColors} the colours, {@link ActionIconHandler},
 * {@link TabContextMenu} and {@link TabDataProvider} handle mouse, menu and actions.
 */
final class TabGroupsPanel extends SimpleToolWindowPanel implements Disposable {

    static final int REFRESH_DELAY_MS = 100;
    /** Editing turns a preview tab into a regular one; give the IDE time to do that before refreshing. */
    static final int REFRESH_AFTER_EDIT_DELAY_MS = 300;

    private final Project project;
    private final DefaultTreeModel model = new DefaultTreeModel(new DefaultMutableTreeNode());
    private final TabGroupsTree tree;
    private final TabGroupsCellRenderer renderer;
    private final FileColors fileColors;
    private final TreeState treeState;
    private final TabDataProvider dataProvider;
    private final Alarm refreshAlarm = new Alarm(this);
    private final PinCleanup pinCleanup = new PinCleanup();
    /** Refreshes when a preview tab is kept open outside the tree, which sends no event (see PreviewTabWatcher). */
    private final PreviewTabWatcher previewTabWatcher = new PreviewTabWatcher(() -> scheduleRefresh(0));
    /** Refreshes when tabs are dragged in the tab bar, which sends no event either (see TabBarWatcher). */
    private final TabBarWatcher tabBarWatcher = new TabBarWatcher(() -> scheduleRefresh(REFRESH_DELAY_MS));
    /** Refreshes when a tab is pinned or unpinned, which sends no event either (see PinnedTabWatcher). */
    private final PinnedTabWatcher pinnedTabWatcher = new PinnedTabWatcher(() -> scheduleRefresh(0));
    /** Set when a refresh was skipped because the tool window was hidden; it is done once the tree is shown. */
    private boolean refreshPending;
    /** Set on the EDT, read by listeners that may run on other threads (see TabGroupsEvents). */
    private volatile OpenTabsSnapshot openTabs = OpenTabsSnapshot.EMPTY;

    TabGroupsPanel(@NotNull Project project) {
        super(true, true);
        this.project = project;

        TabCommands commands = new TabCommands(() -> scheduleRefresh(0));
        ActionIconHandler actionIcons = new ActionIconHandler(project, commands);
        fileColors = new FileColors(project, this, this::repaintTree);
        tree = new TabGroupsTree(project, model, actionIcons, fileColors);
        renderer = new TabGroupsCellRenderer(project, actionIcons::isOverAction, fileColors::foregroundOf);
        tree.setCellRenderer(renderer);
        tree.getEmptyText().setText(TabGroupsBundle.message("toolwindow.empty"));
        TreeHoverListener.DEFAULT.addTo(tree); // hovered row: hover background and the × of the row
        treeState = new TreeState(project, tree);
        actionIcons.installOn(tree);
        new TabNamePopup(tree, renderer, this); // the whole row while its name is cut off
        dataProvider = new TabDataProvider(project, tree, commands);
        tree.addMouseListener(new TabContextMenu(tree, dataProvider, () -> scheduleRefresh(REFRESH_AFTER_EDIT_DELAY_MS)));
        // Like the Project view: Enter and double click open a tab for good (see the Navigatable in TabDataProvider),
        // Delete closes (see its DeleteProvider), typing searches.
        EditSourceOnEnterKeyHandler.install(tree);
        EditSourceOnDoubleClickHandler.install(tree, null);
        TreeSpeedSearch.installOn(tree);
        TabDragAndDrop.install(project, tree, this, () -> scheduleRefresh(0));
        JScrollPane scrollPane = ScrollPaneFactory.createScrollPane(tree, true);
        setContent(scrollPane);
        // While the tool window is hidden, refreshes are skipped (see refresh); catch up once it is shown again.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing() && refreshPending) {
                scheduleRefresh(0);
            }
        });

        Disposer.register(this, previewTabWatcher);
        Disposer.register(this, tabBarWatcher);
        Disposer.register(this, pinnedTabWatcher);
        TabGroupsEvents.subscribe(project, this, () -> openTabs, this::scheduleRefresh,
                () -> fileColors.update(openTabs.entries()), this::repaintTree);
        refresh();
    }

    private void repaintTree() {
        tree.repaint();
    }

    /**
     * Refreshes after a delay. Splitting sends no event of its own, so actions run from the tree also refresh it
     * afterwards.
     */
    void scheduleRefresh(int delayMs) {
        if (refreshAlarm.isDisposed()) return;
        refreshAlarm.cancelAllRequests();
        refreshAlarm.addRequest(this::refresh, delayMs);
    }

    /**
     * The order of the tabs within their group, after the plugin's Tab Order settings. The custom order is the tab
     * bar's as it shows it: by name while <i>Sort tabs alphabetically</i> is on. Pinned tabs first after <i>Keep pinned
     * tabs on the left</i>.
     */
    private static TabOrder tabOrder() {
        OrderSettings order = OrderSettings.getInstance();
        boolean sortedAlphabetically = UISettings.getInstance().getSortTabsAlphabetically();
        Sorting sorting = order.getTabSorting() == Sorting.CUSTOM && sortedAlphabetically
                ? Sorting.NAME : order.getTabSorting();
        return new TabOrder(sorting, AdvancedSettings.getBoolean(EditorTabOption.KEEP_PINNED_TABS_FIRST),
                order.isFoldersOnTop());
    }

    /** The order of the groups, after the plugin's Group Order settings. */
    private static GroupOrder groupOrder(TabGroupingSettings settings) {
        OrderSettings order = OrderSettings.getInstance();
        return new GroupOrder(order.getGroupSorting(), order.isPinnedGroupsFirst(), settings.getCustomGroupOrder());
    }

    /** Rebuilds the tree from the open tabs. Skipped while the tool window is hidden, and done once it is shown. */
    private void refresh() {
        if (project.isDisposed()) return;
        if (!isShowing()) {
            refreshPending = true;
            return;
        }
        refreshPending = false;
        List<TabEntry> entries = ApplicationManager.getApplication()
                .runReadAction((Computable<List<TabEntry>>) () -> OpenTabs.collect(project));
        openTabs = OpenTabsSnapshot.of(entries);
        previewTabWatcher.watch(entries);
        tabBarWatcher.watch(entries);
        pinnedTabWatcher.watch(entries);
        TabGroupingSettings settings = TabGroupingSettings.getInstance(project);
        Set<GroupingRule> rules = settings.getEnabledRules();
        TabTreeNode root = TabTreeBuilder.build(entries, rules, settings.getPinnedGroups(), tabOrder(),
                groupOrder(settings));
        fileColors.update(entries);
        // The unpinned groups are not in the tree, so it needs no rebuild; the settings still announce the change.
        Set<String> emptied = pinCleanup.update(root, settings.getPinnedGroups());
        if (!emptied.isEmpty()) settings.unpinGroups(emptied);

        treeState.rebuild(() -> {
            DefaultMutableTreeNode swingRoot = TreeNodes.toSwing(root);
            renderer.treeRebuilt();
            fileColors.treeRebuilt();
            model.setRoot(swingRoot);
            return swingRoot;
        });
    }

    @Override
    public void uiDataSnapshot(@NotNull DataSink sink) {
        super.uiDataSnapshot(sink);
        dataProvider.uiDataSnapshot(sink);
    }

    @Override
    public void dispose() {
    }
}
