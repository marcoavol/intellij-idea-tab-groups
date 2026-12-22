package ch.marcoavol.tabgroups.changelist;

import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestActionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** <i>Move Tabs to Another Changelist…</i>: when it is offered, and how it gives the open tabs to another changelist. */
public class TestMoveOpenTabs extends FileEditorManagerTestCase {

    private final List<LocalChangeList> addedChangelists = new ArrayList<>();

    @Override
    protected void tearDown() throws Exception {
        try {
            ChangeListManager changelists = ChangeListManager.getInstance(getProject());
            for (LocalChangeList list : addedChangelists) changelists.removeChangeList(list);
            settings().setEnabled(false);
            TabGroupingSettings.getInstance(getProject()).setPinnedGroups(Set.of());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private static ChangelistTabsSettings settings() {
        return ChangelistTabsSettings.getInstance();
    }

    private ChangelistTabs tabs() {
        return ChangelistTabs.getInstance(getProject());
    }

    private VirtualFile open(String path) {
        VirtualFile file = myFixture.addFileToProject(path, "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    /** An inactive changelist. */
    private String addChangelist(String name) {
        LocalChangeList list = ChangeListManager.getInstance(getProject()).addChangeList(name, null);
        addedChangelists.add(list);
        return list.getId();
    }

    private List<String> savedTabs(String changelistId) {
        return tabs().getState().snapshots.get(changelistId).windows.get(0).tabs;
    }

    private Presentation update() {
        AnAction action = ActionManager.getInstance().getAction("TabGroups.MoveTabsToChangelist");
        assertNotNull(action);
        AnActionEvent event = TestActionEvent.createTestEvent(action,
                SimpleDataContext.getProjectContext(getProject()));
        action.update(event);
        return event.getPresentation();
    }

    public void testHiddenWhileTheTabsAreNotSavedPerChangelist() {
        assertFalse(update().isVisible());
    }

    public void testGreyedOutWithoutAnotherChangelist() {
        settings().setEnabled(true);
        Presentation presentation = update();
        assertTrue(presentation.isVisible());
        assertFalse(presentation.isEnabled());

        addChangelist("other");
        assertTrue(update().isEnabled());
    }

    public void testAddsTheOpenTabsAndPinnedGroupsAndClosesThem() {
        settings().setEnabled(true);
        String to = addChangelist("to");
        TabSnapshot saved = new TabSnapshot();
        saved.windows.add(new TabSnapshot.WindowTabs());
        saved.windows.get(0).tabs.add("file:///p/B.txt");
        tabs().getState().snapshots.put(to, saved);
        VirtualFile a = open("A.txt");
        TabGroupingSettings.getInstance(getProject()).setGroupPinned("|m:app", true);

        tabs().moveOpenTabs(to, false);
        assertEquals(List.of("file:///p/B.txt", a.getUrl()), savedTabs(to));
        assertEquals(Set.of("|m:app"), tabs().getState().snapshots.get(to).pinnedGroups);
        assertEmpty(manager.getOpenFiles());
        assertEmpty(TabGroupingSettings.getInstance(getProject()).getPinnedGroups());
    }

    public void testReplacesTheSavedTabs() {
        settings().setEnabled(true);
        String to = addChangelist("to");
        TabSnapshot saved = new TabSnapshot();
        saved.windows.add(new TabSnapshot.WindowTabs());
        saved.windows.get(0).tabs.add("file:///p/B.txt");
        tabs().getState().snapshots.put(to, saved);
        VirtualFile a = open("A.txt");

        tabs().moveOpenTabs(to, true);
        assertEquals(List.of(a.getUrl()), savedTabs(to));
        assertEmpty(manager.getOpenFiles());
    }

    public void testKeepsTheTabsIfTheChangelistNoLongerExists() {
        settings().setEnabled(true);
        VirtualFile a = open("A.txt");
        tabs().moveOpenTabs("deleted", false);
        assertEquals(List.of(a), List.of(manager.getOpenFiles()));
    }

    public void testTheActiveChangelistHasTabsIfSomeAreOpen() {
        String activeId = ChangeListManager.getInstance(getProject()).getDefaultChangeList().getId();
        assertFalse(tabs().hasTabs(activeId));
        VirtualFile a = open("A.txt");
        assertTrue(tabs().hasTabs(activeId));
        manager.closeFile(a);
        assertFalse(tabs().hasTabs(activeId));
    }
}
