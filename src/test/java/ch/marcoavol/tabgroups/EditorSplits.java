package ch.marcoavol.tabgroups;

import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import org.jetbrains.annotations.NotNull;

import javax.swing.SwingConstants;

import static org.junit.Assert.assertNotNull;

/** Splits editor windows in tests and joins them again, without leaving an editor unreleased. */
public final class EditorSplits {

    private EditorSplits() {
    }

    /**
     * Splits the editor window, opens the file in the new one and waits until its editor is created. Unlike opening a
     * file, splitting creates the editor in the background. A tab closed before that leaves its editor unreleased,
     * which fails the test when it ends.
     */
    public static @NotNull EditorWindow split(@NotNull EditorWindow window, @NotNull VirtualFile file) {
        EditorWindow split = window.split(SwingConstants.VERTICAL, true, file, false);
        assertNotNull(split);
        waitForEditor(split, file);
        return split;
    }

    /** Waits until the editor of the file is created in the window, e.g. after the window was split off. */
    public static void waitForEditor(@NotNull EditorWindow window, @NotNull VirtualFile file) {
        EditorComposite composite = window.getComposite(file);
        assertNotNull(composite);
        PlatformTestUtil.waitWhileBusy(() -> !composite.isAvailable());
    }

    /** Joins the editor windows again and lets the IDE release the editors of the closed ones. */
    public static void unsplitAll(@NotNull FileEditorManagerEx manager) {
        manager.unsplitAllWindow();
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
    }
}
