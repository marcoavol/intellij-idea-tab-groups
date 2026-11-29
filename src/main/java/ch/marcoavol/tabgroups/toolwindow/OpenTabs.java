package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.ide.scratch.RootType;
import com.intellij.ide.scratch.ScratchFileService;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.tabs.TabInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the open editor tabs of a project (their labels come from {@link TabLabels}) and acts on single tabs (select,
 * close, pin, keep open). Call on the EDT.
 */
public final class OpenTabs {

    private OpenTabs() {
    }

    /** All tabs of all editor windows (splits); with more than one window, each tab carries its window's label. */
    public static @NotNull List<TabEntry> collect(@NotNull Project project) {
        ProjectFileIndex fileIndex = ProjectFileIndex.getInstance(project);
        EditorWindow[] windows = FileEditorManagerEx.getInstanceEx(project).getWindows();
        List<TabEntry> entries = new ArrayList<>();
        for (int i = 0; i < windows.length; i++) {
            EditorWindow window = windows[i];
            String windowLabel = windows.length > 1 ? TabGroupsBundle.message("toolwindow.editorWindow", i + 1) : null;
            for (VirtualFile file : window.getFileList()) {
                EditorComposite composite = window.getComposite(file);
                if (composite == null || !file.isValid()) continue;
                Module module = fileIndex.getModuleForFile(file);
                RootType scratchRoot = module == null ? ScratchFileService.findRootType(file) : null;
                TabLabels.Directory directory = scratchRoot != null
                        ? TabLabels.scratchDirectoryLabel(project, scratchRoot, file)
                        : TabLabels.directoryLabel(project, fileIndex, file);
                entries.add(new TabEntry(
                        file,
                        window,
                        windowLabel,
                        TabLabels.tabTitle(project, file),
                        module != null ? module.getName() : null,
                        directory.path(),
                        composite.isPreview(),
                        composite.isPinned(),
                        TabLabels.areaOf(fileIndex, file, module, scratchRoot),
                        directory.separator()));
            }
        }
        return entries;
    }

    /** The preview tab of any editor window, if there is one. Cheaper than {@link #collect}: no module lookups. */
    public static @Nullable EditorComposite findPreview(@NotNull Project project) {
        for (EditorWindow window : FileEditorManagerEx.getInstanceEx(project).getWindows()) {
            for (VirtualFile file : window.getFileList()) {
                EditorComposite composite = window.getComposite(file);
                if (composite != null && composite.isPreview()) return composite;
            }
        }
        return null;
    }

    /** Turns the preview tab into a regular tab, as editing or double-clicking it would. */
    public static void keepOpen(@NotNull TabEntry entry) {
        EditorComposite composite = compositeOf(entry);
        if (composite != null && composite.isPreview()) composite.setPreview(false);
    }

    /** Shows the tab in its editor window, optionally moving the focus to the editor. */
    public static void select(@NotNull TabEntry entry, boolean focusEditor) {
        if (!(entry.window() instanceof EditorWindow window) || !(entry.file() instanceof VirtualFile file)) return;
        if (window.isDisposed() || !window.isFileOpen(file)) return;
        window.setAsCurrentWindow(false);
        window.setSelectedComposite(file, focusEditor);
    }

    public static void close(@NotNull TabEntry entry) {
        if (entry.window() instanceof EditorWindow window && entry.file() instanceof VirtualFile file && !window.isDisposed()) {
            window.closeFile(file);
        }
    }

    /** Whether the tab has unsaved changes, as the tab bar's "Close Unmodified Tabs" decides it. */
    public static boolean isModified(@NotNull TabEntry entry) {
        EditorComposite composite = compositeOf(entry);
        return composite != null && composite.isModified();
    }

    public static void setPinned(@NotNull TabEntry entry, boolean pinned) {
        if (entry.window() instanceof EditorWindow window && entry.file() instanceof VirtualFile file
                && !window.isDisposed() && window.isFileOpen(file)) {
            window.setFilePinned(file, pinned);
        }
    }

    public static @Nullable EditorComposite compositeOf(@NotNull TabEntry entry) {
        if (entry.window() instanceof EditorWindow window && entry.file() instanceof VirtualFile file && !window.isDisposed()) {
            return window.getComposite(file);
        }
        return null;
    }

    /**
     * The tab of the entry in its editor window's tab bar. The tab bar keeps its tabs while it is hidden (tab
     * placement <i>None</i>), and the IDE still updates them.
     */
    public static @Nullable TabInfo tabInfoOf(@NotNull TabEntry entry) {
        if (entry.window() instanceof EditorWindow window && entry.file() instanceof VirtualFile file && !window.isDisposed()) {
            return window.getTabbedPane().getTabs().findInfo(file);
        }
        return null;
    }

    /** The current editor window and its selected file. */
    public static boolean isCurrent(@NotNull Project project, @NotNull TabEntry entry) {
        EditorWindow current = FileEditorManagerEx.getInstanceEx(project).getCurrentWindow();
        return current != null && current == entry.window() && entry.file().equals(current.getSelectedFile());
    }
}
