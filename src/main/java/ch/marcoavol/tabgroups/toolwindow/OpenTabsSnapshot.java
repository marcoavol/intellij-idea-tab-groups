package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.newvfs.events.VFileEvent;
import com.intellij.openapi.vfs.newvfs.events.VFileMoveEvent;
import com.intellij.openapi.vfs.newvfs.events.VFilePropertyChangeEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The tabs at the last refresh, their files and paths and whether one is a preview. The listeners of the tool window
 * use it to ignore events about other files.
 */
record OpenTabsSnapshot(@NotNull List<TabEntry> entries, @NotNull Set<VirtualFile> files, @NotNull Set<String> paths,
                        boolean hasPreview) {

    static final OpenTabsSnapshot EMPTY = new OpenTabsSnapshot(List.of(), Set.of(), Set.of(), false);

    static @NotNull OpenTabsSnapshot of(@NotNull List<TabEntry> entries) {
        Set<VirtualFile> files = new HashSet<>();
        Set<String> paths = new HashSet<>();
        for (TabEntry entry : entries) {
            if (entry.file() instanceof VirtualFile file) {
                files.add(file);
                paths.add(file.getPath());
            }
        }
        return new OpenTabsSnapshot(entries, files, paths, entries.stream().anyMatch(TabEntry::preview));
    }

    boolean isOpen(@NotNull VirtualFile file) {
        return files.contains(file);
    }

    boolean isOpen(@NotNull Document document) {
        VirtualFile file = FileDocumentManager.getInstance().getFile(document);
        return file != null && files.contains(file);
    }

    /** Whether a file system event concerns an open tab: the file itself or a directory above it (rename, move, delete). */
    boolean isAffectedBy(@NotNull VFileEvent event) {
        VirtualFile file = event.getFile();
        if (file != null && files.contains(file)) return true;
        List<String> eventPaths = new ArrayList<>(2);
        eventPaths.add(event.getPath());
        if (event instanceof VFileMoveEvent move) eventPaths.add(move.getOldPath());
        if (event instanceof VFilePropertyChangeEvent change && change.isRename()) eventPaths.add(change.getOldPath());
        for (String path : eventPaths) {
            for (String openPath : paths) {
                if (openPath.equals(path) || openPath.startsWith(path + "/")) return true;
            }
        }
        return false;
    }
}
