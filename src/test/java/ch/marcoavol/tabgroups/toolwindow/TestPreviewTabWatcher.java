package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.fileEditor.OpenFileDescriptor;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.FileEditorManagerTestCase;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.util.ui.UIUtil;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * {@link PreviewTabWatcher} against a real editor manager: a preview tab that the IDE turns into a regular tab,
 * as a double click in the Project view does, is reported.
 */
public class TestPreviewTabWatcher extends FileEditorManagerTestCase {

    private final AtomicInteger keptOpen = new AtomicInteger();
    private PreviewTabWatcher watcher;

    /** Turns "Enable preview tab" on for the test and creates the watcher; both are undone after the test. */
    private void prepare() {
        UISettings settings = UISettings.getInstance();
        boolean previewTabEnabled = settings.getOpenInPreviewTabIfPossible();
        settings.setOpenInPreviewTabIfPossible(true);
        Disposer.register(getTestRootDisposable(), () -> settings.setOpenInPreviewTabIfPossible(previewTabEnabled));
        watcher = new PreviewTabWatcher(keptOpen::incrementAndGet);
        Disposer.register(getTestRootDisposable(), watcher);
    }

    private VirtualFile file(String path) {
        return myFixture.addFileToProject(path, "text").getVirtualFile();
    }

    /** Opens the file in the preview tab, as a single click in the Project view does, and waits for its italics. */
    private EditorComposite openInPreview(VirtualFile file) {
        OpenFileDescriptor descriptor = new OpenFileDescriptor(getProject(), file);
        descriptor.setUsePreviewTab(true);
        manager.openEditor(descriptor, false);
        EditorComposite composite = manager.getCurrentWindow().getComposite(file);
        assertNotNull(composite);
        assertTrue(composite.isPreview());
        waitForTabUpdates();
        return composite;
    }

    /** The IDE updates the tabs in coroutines; let them run. */
    private static void waitForTabUpdates() {
        for (int i = 0; i < 10; i++) {
            PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
            UIUtil.pump();
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    public void testRegularTabsAreNotWatched() {
        prepare();
        VirtualFile file = file("a.txt");
        manager.openFile(file, true);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();

        watcher.watch(OpenTabs.collect(getProject()));
        assertEquals(0, watcher.watchedCount());
    }

    public void testKeepingThePreviewTabOpenIsReported() {
        prepare();
        VirtualFile file = file("a.txt");
        EditorComposite composite = openInPreview(file);
        watcher.watch(OpenTabs.collect(getProject()));
        assertEquals(1, watcher.watchedCount());

        // A double click in the Project view opens the file again with the focus, which keeps the tab open.
        manager.openFile(file, true);
        assertFalse(composite.isPreview());
        PlatformTestUtil.waitWithEventsDispatching("kept open tab not reported", () -> keptOpen.get() > 0, 10);
    }

    public void testNoReportWhileTheTabStaysAPreview() {
        prepare();
        VirtualFile file = file("a.txt");
        EditorComposite composite = openInPreview(file);
        watcher.watch(OpenTabs.collect(getProject()));

        // Updating the tab (e.g. its tooltip or colour) while it is still a preview reports nothing.
        manager.updateFilePresentation(file);
        waitForTabUpdates();
        assertTrue(composite.isPreview());
        assertEquals(0, keptOpen.get());
    }

    public void testDisposedWatcherReportsNothing() {
        prepare();
        VirtualFile file = file("a.txt");
        EditorComposite composite = openInPreview(file);
        watcher.watch(OpenTabs.collect(getProject()));
        watcher.dispose();
        assertEquals(0, watcher.watchedCount());

        manager.openFile(file, true);
        assertFalse(composite.isPreview());
        waitForTabUpdates();
        assertEquals(0, keptOpen.get());
    }
}
