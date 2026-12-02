package ch.marcoavol.tabgroups.changelist;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.newvfs.BulkFileListener;
import com.intellij.openapi.vfs.newvfs.events.VFileEvent;
import com.intellij.openapi.vfs.newvfs.events.VFileMoveEvent;
import com.intellij.openapi.vfs.newvfs.events.VFilePropertyChangeEvent;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Keeps the saved tabs with their files when files or directories are moved or renamed. */
public final class MovedFilesListener implements BulkFileListener {

    private final Project project;

    public MovedFilesListener(@NotNull Project project) {
        this.project = project;
    }

    @Override
    public void after(@NotNull List<? extends @NotNull VFileEvent> events) {
        if (!ChangelistTabsSettings.getInstance().isEnabled()) return;
        // Old URL to new URL, in the order of the events.
        Map<String, String> moves = new LinkedHashMap<>();
        for (VFileEvent event : events) {
            String oldPath = event instanceof VFileMoveEvent move ? move.getOldPath()
                    : event instanceof VFilePropertyChangeEvent change && change.isRename() ? change.getOldPath()
                    : null;
            VirtualFile file = event.getFile();
            if (oldPath == null || file == null) continue;
            moves.put(VirtualFileManager.constructUrl(file.getFileSystem().getProtocol(), oldPath), file.getUrl());
        }
        if (moves.isEmpty()) return;
        ApplicationManager.getApplication().invokeLater(() -> {
            ChangelistTabs tabs = ChangelistTabs.getInstance(project);
            moves.forEach(tabs::moved);
        }, project.getDisposed());
    }
}
