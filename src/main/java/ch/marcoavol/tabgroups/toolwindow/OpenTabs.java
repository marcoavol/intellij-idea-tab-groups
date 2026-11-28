package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.fileEditor.FileEditorComposite;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Reads the open editor tabs of a project and works with their preview state. Call on the EDT. */
public final class OpenTabs {

    private OpenTabs() {
    }

    public static @NotNull List<TabEntry> collect(@NotNull Project project) {
        FileEditorManager editorManager = FileEditorManager.getInstance(project);
        ProjectFileIndex fileIndex = ProjectFileIndex.getInstance(project);
        List<TabEntry> entries = new ArrayList<>();
        for (VirtualFile file : editorManager.getOpenFiles()) {
            if (!file.isValid()) continue;
            Module module = fileIndex.getModuleForFile(file);
            entries.add(new TabEntry(
                    file,
                    file.getPresentableName(),
                    module != null ? module.getName() : null,
                    directoryLabel(project, fileIndex, file),
                    isPreview(project, file)));
        }
        return entries;
    }

    /**
     * Language-agnostic package / directory label: below a source root it is the dotted path from that root
     * (like a package), otherwise the path relative to the content root or the project directory.
     */
    static @NotNull String directoryLabel(@NotNull Project project, @NotNull ProjectFileIndex fileIndex,
                                          @NotNull VirtualFile file) {
        VirtualFile dir = file.getParent();
        if (dir == null) return "";

        VirtualFile sourceRoot = fileIndex.getSourceRootForFile(file);
        if (sourceRoot != null) {
            String path = VfsUtilCore.getRelativePath(dir, sourceRoot, '.');
            if (path != null) return path;
        }
        for (VirtualFile root : new VirtualFile[]{fileIndex.getContentRootForFile(file), ProjectUtil.guessProjectDir(project)}) {
            if (root == null) continue;
            String path = VfsUtilCore.getRelativePath(dir, root, '/');
            if (path != null) return path;
        }
        return dir.getPresentableUrl();
    }

    public static boolean isPreview(@NotNull Project project, @NotNull VirtualFile file) {
        FileEditorComposite composite = FileEditorManager.getInstance(project).getComposite(file);
        return composite != null && composite.isPreview();
    }

    /** The file currently shown in the preview tab, if any. */
    public static @Nullable VirtualFile findPreviewFile(@NotNull Project project) {
        for (VirtualFile file : FileEditorManager.getInstance(project).getOpenFiles()) {
            if (isPreview(project, file)) return file;
        }
        return null;
    }

    /** Turns the preview tab of {@code file} into a regular tab, as editing or double-clicking it would. */
    public static void keepOpen(@NotNull Project project, @NotNull VirtualFile file) {
        FileEditorComposite composite = FileEditorManager.getInstance(project).getComposite(file);
        if (composite instanceof EditorComposite editorComposite && editorComposite.isPreview()) {
            editorComposite.setPreview(false);
        }
    }

    public static @Nullable VirtualFile currentFile(@NotNull Project project) {
        VirtualFile[] selected = FileEditorManager.getInstance(project).getSelectedFiles();
        return selected.length > 0 ? selected[0] : null;
    }
}
