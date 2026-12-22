package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import ch.marcoavol.tabgroups.toolwindow.OpenTabs;
import ch.marcoavol.tabgroups.toolwindow.TabGroupsDataKeys;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPromoter;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.actionSystem.ToggleAction;
import com.intellij.openapi.actionSystem.ex.ActionManagerEx;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestActionEvent;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** The registered actions of the tree's context menus and of the tool window menu, run against real editor tabs. */
public class TestTabGroupsActions extends FileEditorManagerTestCase {

    @Override
    protected void tearDown() throws Exception {
        try {
            TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
            for (GroupingRule rule : GroupingRule.values()) settings.setEnabled(rule, false);
            settings.unpinGroups(Set.copyOf(settings.getPinnedGroups()));
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    private static AnAction action(String id) {
        AnAction action = ActionManager.getInstance().getAction(id);
        assertNotNull("action " + id + " is not registered", action);
        return action;
    }

    private AnActionEvent event(AnAction action, SimpleDataContext.Builder data) {
        return TestActionEvent.createTestEvent(action, data.add(CommonDataKeys.PROJECT, getProject()).build());
    }

    private AnActionEvent groupEvent(AnAction action, List<TabTreeNode> path) {
        return event(action, SimpleDataContext.builder()
                .add(TabGroupsDataKeys.SELECTED_GROUP, path.get(path.size() - 1))
                .add(TabGroupsDataKeys.SELECTED_GROUP_PATH, path));
    }

    private AnActionEvent tabEvent(AnAction action, TabEntry tab, List<TabEntry> siblings) {
        return event(action, SimpleDataContext.builder()
                .add(TabGroupsDataKeys.SELECTED_TAB, tab)
                .add(TabGroupsDataKeys.SELECTED_TAB_SIBLINGS, siblings));
    }

    private static Presentation update(AnAction action, AnActionEvent event) {
        action.update(event);
        return event.getPresentation();
    }

    private TabEntry entry(VirtualFile file) {
        return OpenTabs.collect(getProject()).stream().filter(entry -> entry.file().equals(file)).findFirst()
                .orElseThrow();
    }

    /** Root and directory group of the open tabs grouped by package; the group is the one with the given label. */
    private List<TabTreeNode> directoryPath(String label) {
        TabTreeNode root = TabTreeBuilder.build(OpenTabs.collect(getProject()), EnumSet.of(GroupingRule.PACKAGE),
                TabGroupingSettings.getInstance(getProject()).getPinnedGroups());
        TabTreeNode group = root.getChildren().stream().filter(node -> node.getLabel().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("no group " + label));
        return List.of(root, group);
    }

    public void testGroupActionsAreHiddenWithoutASelectedGroup() {
        for (String id : List.of("TabGroups.CloseGroup", "TabGroups.CloseGroupsAbove", "TabGroups.CloseGroupsBelow",
                "TabGroups.CloseOtherGroups", "TabGroups.CloseAllGroups", "TabGroups.CloseUnmodifiedInGroup",
                "TabGroups.Pin")) {
            AnAction action = action(id);
            assertFalse(id, update(action, event(action, SimpleDataContext.builder())).isVisible());
        }
    }

    public void testCloseGroupClosesItsUnpinnedTabs() {
        VirtualFile a1 = open("a/A1.txt");
        VirtualFile a2 = open("a/A2.txt");
        VirtualFile b1 = open("b/B1.txt");
        OpenTabs.setPinned(entry(a2), true);

        AnAction action = action("TabGroups.CloseGroup");
        AnActionEvent event = groupEvent(action, directoryPath("a"));
        Presentation presentation = update(action, event);
        assertTrue(presentation.isVisible());
        assertTrue(presentation.isEnabled());
        action.actionPerformed(event);

        assertFalse(manager.isFileOpen(a1));
        assertTrue("pinned tabs stay open", manager.isFileOpen(a2));
        assertTrue(manager.isFileOpen(b1));
    }

    public void testCloseGroupIsDisabledWhenAllItsTabsArePinned() {
        VirtualFile a1 = open("a/A1.txt");
        OpenTabs.setPinned(entry(a1), true);
        AnAction action = action("TabGroups.CloseGroup");
        Presentation presentation = update(action, groupEvent(action, directoryPath("a")));
        assertTrue(presentation.isVisible());
        assertFalse(presentation.isEnabled());
    }

    public void testCloseOtherGroupsAndGroupsBelow() {
        VirtualFile a1 = open("a/A1.txt");
        VirtualFile b1 = open("b/B1.txt");
        VirtualFile c1 = open("c/C1.txt");

        AnAction below = action("TabGroups.CloseGroupsBelow");
        AnActionEvent belowEvent = groupEvent(below, directoryPath("b"));
        assertTrue(update(below, belowEvent).isEnabled());
        below.actionPerformed(belowEvent);
        assertFalse(manager.isFileOpen(c1));
        assertTrue(manager.isFileOpen(a1));

        AnAction others = action("TabGroups.CloseOtherGroups");
        AnActionEvent othersEvent = groupEvent(others, directoryPath("b"));
        others.actionPerformed(othersEvent);
        assertFalse(manager.isFileOpen(a1));
        assertTrue(manager.isFileOpen(b1));

        AnAction above = action("TabGroups.CloseGroupsAbove");
        assertFalse("no groups left above", update(above, groupEvent(above, directoryPath("b"))).isEnabled());
    }

    public void testCloseAllGroupsKeepsPinnedTabs() {
        VirtualFile a1 = open("a/A1.txt");
        VirtualFile b1 = open("b/B1.txt");
        OpenTabs.setPinned(entry(b1), true);

        AnAction action = action("TabGroups.CloseAllGroups");
        action.actionPerformed(groupEvent(action, directoryPath("a")));
        assertFalse(manager.isFileOpen(a1));
        assertTrue(manager.isFileOpen(b1));
    }

    public void testCloseAboveAndBelowFollowTheSiblingOrder() {
        VirtualFile first = open("A.txt");
        VirtualFile middle = open("B.txt");
        VirtualFile last = open("C.txt");
        List<TabEntry> siblings = List.of(entry(first), entry(middle), entry(last));

        AnAction below = action("TabGroups.CloseBelow");
        AnActionEvent belowEvent = tabEvent(below, entry(middle), siblings);
        assertTrue(update(below, belowEvent).isEnabled());
        below.actionPerformed(belowEvent);
        assertFalse(manager.isFileOpen(last));
        assertTrue(manager.isFileOpen(first));

        AnAction above = action("TabGroups.CloseAbove");
        AnActionEvent aboveEvent = tabEvent(above, entry(middle), siblings);
        above.actionPerformed(aboveEvent);
        assertFalse(manager.isFileOpen(first));
        assertTrue(manager.isFileOpen(middle));

        AnActionEvent nothingAbove = tabEvent(above, siblings.get(0), siblings);
        Presentation presentation = update(above, nothingAbove);
        assertTrue(presentation.isVisible());
        assertFalse(presentation.isEnabled());
        assertFalse(update(above, event(above, SimpleDataContext.builder())).isVisible());
    }

    public void testPinGroupTogglesThePinAndItsText() {
        open("a/A1.txt");
        AnAction action = action("TabGroups.Pin");

        AnActionEvent pin = groupEvent(action, directoryPath("a"));
        assertEquals(TabGroupsBundle.message("action.TabGroups.PinGroup.text"), update(action, pin).getText());
        action.actionPerformed(pin);
        assertTrue(directoryPath("a").get(1).isPinned());

        AnActionEvent unpin = groupEvent(action, directoryPath("a"));
        assertEquals(TabGroupsBundle.message("action.TabGroups.UnpinGroup.text"), update(action, unpin).getText());
        action.actionPerformed(unpin);
        assertFalse(directoryPath("a").get(1).isPinned());
    }

    public void testTabActionsAreHiddenWithoutASelectedTab() {
        for (String id : List.of("TabGroups.Pin", "TabGroups.SplitRight", "TabGroups.SplitAndMoveRight",
                "TabGroups.SplitDown", "TabGroups.SplitAndMoveDown")) {
            AnAction action = action(id);
            assertFalse(id, update(action, event(action, SimpleDataContext.builder())).isVisible());
        }
    }

    public void testPinTabPinsTheClickedTabNotTheSelectedOne() {
        VirtualFile clicked = open("A.txt");
        VirtualFile selected = open("B.txt");
        AnAction action = action("TabGroups.Pin");

        AnActionEvent pin = tabEvent(action, entry(clicked), List.of());
        assertEquals(TabGroupsBundle.message("action.TabGroups.PinTab.text"), update(action, pin).getText());
        action.actionPerformed(pin);
        assertTrue(entry(clicked).pinned());
        assertFalse(entry(selected).pinned());

        AnActionEvent unpin = tabEvent(action, entry(clicked), List.of());
        assertEquals(TabGroupsBundle.message("action.TabGroups.UnpinTab.text"), update(action, unpin).getText());
        action.actionPerformed(unpin);
        assertFalse(entry(clicked).pinned());
    }

    /** Pinning a tab sends no event, so with the shortcut nothing else would refresh the tree. */
    public void testPinTabRefreshesTheTree() {
        VirtualFile file = open("A.txt");
        AtomicInteger refreshes = new AtomicInteger();
        AnAction action = action("TabGroups.Pin");
        action.actionPerformed(event(action, SimpleDataContext.builder()
                .add(TabGroupsDataKeys.SELECTED_TAB, entry(file))
                .add(TabGroupsDataKeys.REFRESH, refreshes::incrementAndGet)));
        assertEquals(1, refreshes.get());
    }

    /** The IDE's action is enabled in the tree too, where it would pin the tab selected in the editor window. */
    public void testPinHasTheShortcutOfTheIdesActionAndGoesBeforeIt() {
        assertEquals("PinActiveTab", ActionManagerEx.getInstanceEx().getActionBinding("TabGroups.Pin"));
        AnAction pin = action("TabGroups.Pin");
        List<AnAction> actions = List.of(action("PinActiveTab"), pin);
        assertEquals(List.of(pin), ((ActionPromoter) pin).promote(actions, DataContext.EMPTY_CONTEXT));
    }

    public void testSplitRightOpensTheClickedTabInANewEditorWindow() {
        VirtualFile clicked = open("A.txt");
        VirtualFile selected = open("B.txt");
        EditorWindow primary = manager.getCurrentWindow();
        try {
            AnAction action = action("TabGroups.SplitRight");
            AnActionEvent event = tabEvent(action, entry(clicked), List.of());
            assertTrue(update(action, event).isEnabledAndVisible());
            action.actionPerformed(event);

            EditorWindow split = manager.getCurrentWindow();
            assertNotSame(primary, split);
            EditorSplits.waitForEditor(split, clicked);
            assertEquals(List.of(clicked), split.getFileList());
            assertEquals(List.of(clicked, selected), primary.getFileList());
        } finally {
            EditorSplits.unsplitAll(manager);
        }
    }

    public void testSplitAndMoveDownMovesTheClickedTabWithItsPin() {
        VirtualFile clicked = open("A.txt");
        VirtualFile selected = open("B.txt");
        OpenTabs.setPinned(entry(clicked), true);
        EditorWindow primary = manager.getCurrentWindow();
        try {
            AnAction action = action("TabGroups.SplitAndMoveDown");
            AnActionEvent event = tabEvent(action, entry(clicked), List.of());
            assertTrue(update(action, event).isEnabledAndVisible());
            action.actionPerformed(event);

            EditorWindow split = manager.getCurrentWindow();
            assertNotSame(primary, split);
            EditorSplits.waitForEditor(split, clicked);
            assertEquals(List.of(clicked), split.getFileList());
            assertTrue(split.isFilePinned(clicked));
            assertEquals(List.of(selected), primary.getFileList());
        } finally {
            EditorSplits.unsplitAll(manager);
        }
    }

    public void testSplitAndMoveNeedsAnotherTabInTheWindow() {
        VirtualFile only = open("A.txt");
        AnAction move = action("TabGroups.SplitAndMoveRight");
        Presentation presentation = update(move, tabEvent(move, entry(only), List.of()));
        assertTrue(presentation.isVisible());
        assertFalse(presentation.isEnabled());
        AnAction split = action("TabGroups.SplitRight");
        assertTrue(update(split, tabEvent(split, entry(only), List.of())).isVisible());
    }

    private static List<Object> filesOf(TabTreeNode group) {
        return group.getEntries().stream().map(TabEntry::file).toList();
    }

    public void testSplitRightOpensTheTabsOfAGroupAndItsSubgroupsInANewEditorWindow() {
        VirtualFile a1 = open("a/A1.txt");
        VirtualFile a2 = open("a/sub/A2.txt");
        VirtualFile b1 = open("b/B1.txt");
        OpenTabs.setPinned(entry(a2), true);
        EditorWindow primary = manager.getCurrentWindow();
        try {
            List<TabTreeNode> path = directoryPath("a");
            AnAction action = action("TabGroups.SplitRight");
            AnActionEvent event = groupEvent(action, path);
            assertTrue(update(action, event).isEnabledAndVisible());
            action.actionPerformed(event);

            EditorWindow split = manager.getCurrentWindow();
            assertNotSame(primary, split);
            EditorSplits.waitForEditor(split, a1);
            EditorSplits.waitForEditor(split, a2);
            // Pinned tabs may come first in the tab bar, so the order is checked when moving, without pins.
            assertSameElements(split.getFileList(), a1, a2);
            assertTrue(split.isFilePinned(a2));
            assertFalse(split.isFilePinned(a1));
            assertSameElements(primary.getFileList(), a1, a2, b1);
        } finally {
            EditorSplits.unsplitAll(manager);
        }
    }

    public void testSplitAndMoveRightMovesTheTabsOfAGroup() {
        VirtualFile a1 = open("a/A1.txt");
        VirtualFile a2 = open("a/sub/A2.txt");
        VirtualFile b1 = open("b/B1.txt");
        EditorWindow primary = manager.getCurrentWindow();
        primary.setSelectedComposite(a2, false);
        try {
            List<TabTreeNode> path = directoryPath("a");
            List<Object> groupFiles = filesOf(path.get(1));
            assertSameElements(groupFiles, a1, a2);
            AnAction action = action("TabGroups.SplitAndMoveRight");
            AnActionEvent event = groupEvent(action, path);
            assertTrue(update(action, event).isEnabledAndVisible());
            action.actionPerformed(event);

            EditorWindow split = manager.getCurrentWindow();
            assertNotSame(primary, split);
            EditorSplits.waitForEditor(split, a1);
            EditorSplits.waitForEditor(split, a2);
            assertEquals(groupFiles, split.getFileList());
            assertEquals("the tab the old window showed", a2, split.getSelectedFile());
            assertEquals(List.of(b1), primary.getFileList());
        } finally {
            EditorSplits.unsplitAll(manager);
        }
    }

    public void testSplitAndMoveOfAGroupNeedsAnotherTabInTheWindow() {
        open("a/A1.txt");
        open("a/A2.txt");
        List<TabTreeNode> path = directoryPath("a");

        AnAction move = action("TabGroups.SplitAndMoveDown");
        Presentation presentation = update(move, groupEvent(move, path));
        assertTrue(presentation.isVisible());
        assertFalse(presentation.isEnabled());
        AnAction split = action("TabGroups.SplitDown");
        assertTrue(update(split, groupEvent(split, path)).isEnabled());
        assertFalse("not for the root", update(split, groupEvent(split, path.subList(0, 1))).isVisible());
    }

    public void testGroupByTogglesTheRules() {
        TabGroupingSettings settings = TabGroupingSettings.getInstance(getProject());
        ToggleAction module = (ToggleAction) action("TabGroups.GroupByModule");
        ToggleAction pkg = (ToggleAction) action("TabGroups.GroupByPackage");

        module.setSelected(event(module, SimpleDataContext.builder()), true);
        assertTrue(settings.isEnabled(GroupingRule.MODULE));
        assertTrue(module.isSelected(event(module, SimpleDataContext.builder())));
        assertFalse(pkg.isSelected(event(pkg, SimpleDataContext.builder())));

        module.setSelected(event(module, SimpleDataContext.builder()), false);
        assertFalse(settings.isEnabled(GroupingRule.MODULE));
    }

    public void testFlattenViewIsOnlyEnabledWhileGroupingByPackage() {
        AnAction flatten = action("TabGroups.FlattenView");
        assertFalse(update(flatten, event(flatten, SimpleDataContext.builder())).isEnabled());
        TabGroupingSettings.getInstance(getProject()).setEnabled(GroupingRule.PACKAGE, true);
        assertTrue(update(flatten, event(flatten, SimpleDataContext.builder())).isEnabled());
    }
}
