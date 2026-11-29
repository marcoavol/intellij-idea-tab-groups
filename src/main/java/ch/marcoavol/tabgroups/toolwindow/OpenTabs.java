package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.tree.Area;
import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.ide.scratch.RootType;
import com.intellij.ide.scratch.ScratchFileService;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.fileEditor.UniqueVFilePathBuilder;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorTabPresentationUtil;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.roots.LibraryOrSdkOrderEntry;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.util.io.FileUtilRt;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.tabs.TabInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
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
            String windowLabel = windows.length > 1 ? TabGroupsBundle.message("toolwindow.editorWindow", i + 1) : null;
            for (VirtualFile file : window.getFileList()) {
                EditorComposite composite = window.getComposite(file);
                if (composite == null || !file.isValid()) continue;
                Module module = fileIndex.getModuleForFile(file);
                RootType scratchRoot = module == null ? ScratchFileService.findRootType(file) : null;
                Area area = module != null ? null
                        : scratchRoot != null ? Area.SCRATCHES_AND_CONSOLES
                        : isInLibrary(fileIndex, file) ? Area.EXTERNAL_LIBRARIES
                        : null;
                Directory directory = scratchRoot != null ? scratchDirectoryLabel(project, scratchRoot, file)
                                                          : directoryLabel(project, fileIndex, file);
                entries.add(new TabEntry(
                        file,
                        window,
                        windowLabel,
                        tabTitle(project, file),
                        module != null ? module.getName() : null,
                        directory.path(),
                        composite.isPreview(),
                        composite.isPinned(),
                        area,
                        directory.separator()));
            }
        }
        return entries;
    }

    /**
     * The tab bar's title of the file while the tab bar is shown. {@link EditorTabPresentationUtil#getEditorTabTitle}
     * makes names unique among all files of the project while the tab placement is <i>None</i> (as this tool window
     * needs it), but only among the open tabs while the tab bar is shown. This does the latter, from the same parts:
     * titles of other plugins, then the unique name among the open tabs with <i>Show directory for non-unique file
     * names</i> on, without the extension if <i>Show file extension</i> is off (see the platform's
     * {@code UniqueNameEditorTabTitleProvider}), then the file's name.
     */
    static @NotNull String tabTitle(@NotNull Project project, @NotNull VirtualFile file) {
        String custom = EditorTabPresentationUtil.getCustomEditorTabTitle(project, file);
        if (custom != null) return custom;
        UISettings settings = UISettings.getInstance();
        if (settings.getShowDirectoryForNonUniqueFilenames() && !DumbService.isDumb(project)) {
            String unique = ReadAction.compute(() ->
                    UniqueVFilePathBuilder.getInstance().getUniqueVirtualFilePathWithinOpenedFileEditors(project, file));
            if (settings.getHideKnownExtensionInTabs()) {
                String withoutExtension = FileUtilRt.getNameWithoutExtension(unique);
                if (!withoutExtension.isEmpty() && !withoutExtension.endsWith(File.separator)) unique = withoutExtension;
            }
            if (!unique.equals(file.getName())) return unique;
        }
        return file.getPresentableName();
    }

    /** Whether the file belongs to a library or SDK, i.e. is listed under "External Libraries" in the Project view. */
    private static boolean isInLibrary(@NotNull ProjectFileIndex fileIndex, @NotNull VirtualFile file) {
        if (!fileIndex.isInLibrary(file)) return false;
        return fileIndex.getOrderEntriesForFile(file).stream().anyMatch(LibraryOrSdkOrderEntry.class::isInstance);
    }

    /**
     * Directory label of a scratch file, as the Project view's "Scratches and Consoles" shows it: the root (e.g.
     * "Scratches" or "Extensions") followed by the folders below it, each under the name the root gives it (e.g. the
     * plugin name "Database Tools and SQL" for the folder {@code com.intellij.database}).
     */
    static @NotNull Directory scratchDirectoryLabel(@NotNull Project project, @NotNull RootType rootType,
                                                    @NotNull VirtualFile file) {
        List<String> names = new ArrayList<>();
        VirtualFile root = ScratchFileService.getInstance().getVirtualFile(rootType);
        VirtualFile dir = file.getParent();
        if (root != null && dir != null && VfsUtilCore.isAncestor(root, dir, false)) {
            for (; !dir.equals(root); dir = dir.getParent()) {
                String name = rootType.substituteName(project, dir);
                names.add(0, name != null && !name.isEmpty() ? name : dir.getName());
            }
        }
        if (!rootType.isHidden()) names.add(0, rootType.getDisplayName());
        return new Directory(String.join("/", names), '/');
    }

    /** A package or directory label and the separator of its levels ({@code '.'} for packages). */
    record Directory(@NotNull String path, char separator) {
    }

    /**
     * Language-agnostic package / directory label: below a source root (or, for library classes without sources,
     * a class root) it is the dotted path from that root (like a package), otherwise the path relative to the
     * content root or the project directory.
     */
    static @NotNull Directory directoryLabel(@NotNull Project project, @NotNull ProjectFileIndex fileIndex,
                                             @NotNull VirtualFile file) {
        VirtualFile dir = file.getParent();
        if (dir == null) return new Directory("", '/');

        VirtualFile classRoot = fileIndex.isInLibraryClasses(file) ? fileIndex.getClassRootForFile(file) : null;
        for (VirtualFile root : new VirtualFile[]{fileIndex.getSourceRootForFile(file), classRoot}) {
            if (root == null) continue;
            String path = VfsUtilCore.getRelativePath(dir, root, '.');
            if (path != null) return new Directory(path, '.');
        }
        for (VirtualFile root : new VirtualFile[]{fileIndex.getContentRootForFile(file), ProjectUtil.guessProjectDir(project)}) {
            if (root == null) continue;
            String path = VfsUtilCore.getRelativePath(dir, root, '/');
            if (path != null) return new Directory(path, '/');
        }
        return new Directory(dir.getPresentableUrl(), File.separatorChar);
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
