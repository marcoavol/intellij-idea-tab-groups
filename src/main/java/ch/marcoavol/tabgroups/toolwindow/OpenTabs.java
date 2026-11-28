package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.roots.JdkOrderEntry;
import com.intellij.openapi.roots.LibraryOrSdkOrderEntry;
import com.intellij.openapi.roots.OrderEntry;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Reads the open editor tabs of a project and acts on single tabs (select, close, pin, keep open). Call on the EDT. */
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
            String windowLabel = windows.length > 1 ? "Editor " + (i + 1) : null;
            for (VirtualFile file : window.getFileList()) {
                EditorComposite composite = window.getComposite(file);
                if (composite == null || !file.isValid()) continue;
                Module module = fileIndex.getModuleForFile(file);
                String moduleName = module != null ? module.getName() : null;
                String library = null;
                LibraryOrSdkOrderEntry libraryEntry = module == null ? libraryEntryOf(fileIndex, file) : null;
                if (libraryEntry != null) {
                    library = libraryEntry.getPresentableName();
                    moduleName = libraryGroupLabel(fileIndex, file, libraryEntry);
                }
                entries.add(new TabEntry(
                        file,
                        window,
                        windowLabel,
                        file.getPresentableName(),
                        moduleName,
                        directoryLabel(project, fileIndex, file),
                        composite.isPreview(),
                        composite.isPinned(),
                        library));
            }
        }
        return entries;
    }

    /** The library or SDK (as listed under "External Libraries") that contains the file, if any. */
    private static @Nullable LibraryOrSdkOrderEntry libraryEntryOf(@NotNull ProjectFileIndex fileIndex,
                                                                   @NotNull VirtualFile file) {
        if (!fileIndex.isInLibrary(file)) return null;
        for (OrderEntry entry : fileIndex.getOrderEntriesForFile(file)) {
            if (entry instanceof LibraryOrSdkOrderEntry libraryEntry) return libraryEntry;
        }
        return null;
    }

    /**
     * Name of the module group for a library file. A JDK from Java 9 on is split into Java modules, which the Project
     * view shows as library roots below the JDK (e.g. {@code < 18 > › java.base}); the group is named after that
     * Java module. Libraries and older JDKs (one archive per root) use the name the Project view shows for them.
     */
    private static @NotNull String libraryGroupLabel(@NotNull ProjectFileIndex fileIndex, @NotNull VirtualFile file,
                                                     @NotNull LibraryOrSdkOrderEntry libraryEntry) {
        if (libraryEntry instanceof JdkOrderEntry) {
            VirtualFile root = fileIndex.getSourceRootForFile(file);
            if (root == null) root = fileIndex.getClassRootForFile(file);
            // A Java module is a directory inside src.zip or the jrt file system, not the root of an archive.
            if (root != null && root.getParent() != null && !root.getName().isEmpty()) return root.getName();
        }
        return libraryEntry.getPresentableName();
    }

    /**
     * Language-agnostic package / directory label: below a source root (or, for library classes without sources,
     * a class root) it is the dotted path from that root (like a package), otherwise the path relative to the
     * content root or the project directory.
     */
    static @NotNull String directoryLabel(@NotNull Project project, @NotNull ProjectFileIndex fileIndex,
                                          @NotNull VirtualFile file) {
        VirtualFile dir = file.getParent();
        if (dir == null) return "";

        VirtualFile classRoot = fileIndex.isInLibraryClasses(file) ? fileIndex.getClassRootForFile(file) : null;
        for (VirtualFile root : new VirtualFile[]{fileIndex.getSourceRootForFile(file), classRoot}) {
            if (root == null) continue;
            String path = VfsUtilCore.getRelativePath(dir, root, '.');
            if (path != null) return path;
        }
        for (VirtualFile root : new VirtualFile[]{fileIndex.getContentRootForFile(file), ProjectUtil.guessProjectDir(project)}) {
            if (root == null) continue;
            String path = VfsUtilCore.getRelativePath(dir, root, '/');
            if (path != null) return path;
        }
        return dir.getPresentableUrl();
    }

    /** The file currently shown in a preview tab, if any. */
    public static @Nullable TabEntry findPreview(@NotNull Project project) {
        for (TabEntry entry : collect(project)) {
            if (entry.preview()) return entry;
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

    /** The current editor window and its selected file. */
    public static boolean isCurrent(@NotNull Project project, @NotNull TabEntry entry) {
        EditorWindow current = FileEditorManagerEx.getInstanceEx(project).getCurrentWindow();
        return current != null && current == entry.window() && entry.file().equals(current.getSelectedFile());
    }
}
