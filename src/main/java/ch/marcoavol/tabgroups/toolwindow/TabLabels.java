package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.Area;
import com.intellij.ide.scratch.RootType;
import com.intellij.ide.scratch.ScratchFileService;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileEditor.UniqueVFilePathBuilder;
import com.intellij.openapi.fileEditor.impl.EditorTabPresentationUtil;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.roots.LibraryOrSdkOrderEntry;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.util.Computable;
import com.intellij.openapi.util.io.FileUtilRt;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * What the tree shows for an open file and where it puts it: the tab title, the area outside the modules and the
 * package or directory label (see {@link ch.marcoavol.tabgroups.tree.TabEntry}).
 */
final class TabLabels {

    private TabLabels() {
    }

    /**
     * The area outside the modules a file is grouped under, like the top-level nodes of the Project view, or
     * {@code null} for files of a module and files the Project view does not show.
     *
     * @param scratchRoot the scratch root of the file if it is a scratch file outside the modules
     */
    static @Nullable Area areaOf(@NotNull ProjectFileIndex fileIndex, @NotNull VirtualFile file, @Nullable Module module,
                                 @Nullable RootType scratchRoot) {
        return module != null ? null
                : scratchRoot != null ? Area.SCRATCHES_AND_CONSOLES
                : isInLibrary(fileIndex, file) ? Area.EXTERNAL_LIBRARIES
                : null;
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
            String unique = ApplicationManager.getApplication().runReadAction((Computable<String>) () ->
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
}
