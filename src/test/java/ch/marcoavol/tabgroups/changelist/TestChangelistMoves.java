package ch.marcoavol.tabgroups.changelist;

import com.intellij.notification.Notification;
import com.intellij.notification.Notifications;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import com.intellij.testFramework.FileEditorManagerTestCase;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** After all files of a changelist were moved to another one, its tabs are asked about only if either has any. */
public class TestChangelistMoves extends FileEditorManagerTestCase {

    private final List<Notification> notifications = new ArrayList<>();
    private LocalChangeList active;
    private LocalChangeList other;

    @Override
    public void setUp() {
        super.setUp();
        ChangelistTabsSettings.getInstance().setEnabled(true);
        ChangeListManager changelists = ChangeListManager.getInstance(getProject());
        active = changelists.getDefaultChangeList();
        other = changelists.addChangeList("Other", null);
        getProject().getMessageBus().connect(getTestRootDisposable())
                .subscribe(Notifications.TOPIC, new Notifications() {
                    @Override
                    public void notify(@NotNull Notification notification) {
                        notifications.add(notification);
                    }
                });
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            notifications.forEach(Notification::expire);
            ChangeListManager.getInstance(getProject()).removeChangeList(other);
            ChangelistTabsSettings.getInstance().setEnabled(false);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private void openTab() {
        manager.openFile(myFixture.addFileToProject("A.txt", "text").getVirtualFile(), true);
    }

    private void moveAllFiles(LocalChangeList from, LocalChangeList to) {
        ChangelistMoves.getInstance(getProject()).handleTabs(from.getId(), to.getId());
    }

    public void testDoesNotAskIfNeitherChangelistHasTabs() {
        moveAllFiles(active, other);
        moveAllFiles(other, active);
        assertEmpty(notifications);
    }

    public void testAsksIfTheEmptiedChangelistHasTabs() {
        openTab();
        moveAllFiles(active, other);
        assertSize(1, notifications);
    }

    /** Replacing then lets the other changelist start afresh. */
    public void testAsksIfOnlyTheOtherChangelistHasTabs() {
        openTab();
        moveAllFiles(other, active);
        assertSize(1, notifications);
    }
}
