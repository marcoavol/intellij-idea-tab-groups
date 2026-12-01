package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import java.util.List;

/** {@link TabBarWatcher} against a real editor manager: it watches the tab bars of the editor windows with tabs. */
public class TestTabBarWatcher extends FileEditorManagerTestCase {

    public void testWatchesTheTabBarsOfTheWindowsWithTabs() {
        TabBarWatcher watcher = new TabBarWatcher(() -> {
        });
        Disposer.register(getTestRootDisposable(), watcher);
        VirtualFile file = myFixture.addFileToProject("a.txt", "text").getVirtualFile();
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();

        watcher.watch(OpenTabs.collect(getProject()));
        assertEquals(1, watcher.watchedCount());
        watcher.watch(OpenTabs.collect(getProject()));
        assertEquals("watched once", 1, watcher.watchedCount());
        watcher.watch(List.of());
        assertEquals(0, watcher.watchedCount());
    }
}
