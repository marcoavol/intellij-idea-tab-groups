package ch.marcoavol.tabgroups;

import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * Test helpers for editor windows (splits). The IDE creates the editors of a tab in the background; a tab that is
 * closed before its editors exist leaves them unreleased, which fails the test now and then at its end.
 */
public final class EditorWindows {

    private EditorWindows() {
    }

    /** Waits until the editors of all open tabs have been created. */
    public static void awaitEditors(@NotNull FileEditorManagerEx manager) {
        PlatformTestUtil.waitWithEventsDispatching("the editors of the open tabs were not created", () ->
                Arrays.stream(manager.getWindows())
                        .flatMap(window -> window.getAllComposites().stream())
                        .allMatch(EditorComposite::isAvailable), 10);
    }

    /**
     * Closes the tabs of all editor windows once their editors exist, which also joins the windows again, and lets the
     * IDE release the editors before the test ends.
     */
    public static void closeAllAndUnsplit(@NotNull FileEditorManagerEx manager) {
        awaitEditors(manager);
        for (EditorWindow window : manager.getWindows()) {
            for (VirtualFile file : window.getFileList()) window.closeFile(file);
        }
        manager.unsplitAllWindow();
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
    }
}
