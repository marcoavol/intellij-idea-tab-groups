package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import java.util.concurrent.atomic.AtomicInteger;

/** {@link PinnedTabWatcher} against a real editor manager: pinning and unpinning a tab as the IDE does is reported. */
public class TestPinnedTabWatcher extends FileEditorManagerTestCase {

    private final AtomicInteger changes = new AtomicInteger();

    private VirtualFile open() {
        VirtualFile file = myFixture.addFileToProject("a.txt", "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        return file;
    }

    private PinnedTabWatcher watchOpenTabs() {
        PinnedTabWatcher watcher = new PinnedTabWatcher(changes::incrementAndGet);
        Disposer.register(getTestRootDisposable(), watcher);
        watcher.watch(OpenTabs.collect(getProject()));
        return watcher;
    }

    public void testPinningAndUnpinningAreReported() {
        VirtualFile file = open();
        PinnedTabWatcher watcher = watchOpenTabs();
        manager.getCurrentWindow().setFilePinned(file, true);
        assertEquals(1, changes.get());

        watcher.watch(OpenTabs.collect(getProject()));
        manager.getCurrentWindow().setFilePinned(file, false);
        assertEquals("reported once, also when watched again", 2, changes.get());
    }

    public void testOtherChangesAreNotReported() {
        VirtualFile file = open();
        watchOpenTabs();
        manager.getCurrentWindow().getComposite(file).getComponent().putClientProperty("other", true);
        assertEquals(0, changes.get());
    }

    public void testDisposedWatcherReportsNothing() {
        VirtualFile file = open();
        watchOpenTabs().dispose();
        manager.getCurrentWindow().setFilePinned(file, true);
        assertEquals(0, changes.get());
    }
}
