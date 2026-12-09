package ch.marcoavol.tabgroups.changelist;

import ch.marcoavol.tabgroups.settings.TabGroupingSettings;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.newvfs.NewVirtualFile;
import com.intellij.openapi.vfs.newvfs.NewVirtualFileSystem;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Saves the open tabs of a project into a {@link TabSnapshot} and replaces them with the tabs of another, or opens
 * those in addition. Call on the EDT.
 *
 * <p>The layout of the splits is not restored, as the IDE has no public API for it: the saved windows go to the
 * windows of the main frame by index, and the tabs of further ones to the last. Floating windows ("Open in New Window")
 * are closed; their tabs are saved with the first window.
 */
final class TabSwitcher {

    private TabSwitcher() {
    }

    static @NotNull TabSnapshot capture(@NotNull Project project) {
        FileEditorManagerEx manager = FileEditorManagerEx.getInstanceEx(project);
        TabSnapshot snapshot = new TabSnapshot();
        List<EditorWindow> mainWindows = mainWindows(manager);
        for (EditorWindow window : mainWindows) snapshot.windows.add(tabsOf(window));
        for (EditorWindow window : manager.getWindows()) {
            if (!window.getOwner().isFloating()) continue;
            if (snapshot.windows.isEmpty()) snapshot.windows.add(new TabSnapshot.WindowTabs());
            TabSnapshot.WindowTabs first = snapshot.windows.get(0);
            TabSnapshot.WindowTabs floating = tabsOf(window);
            first.tabs.addAll(floating.tabs);
            first.pinnedTabs.addAll(floating.pinnedTabs);
        }
        snapshot.currentWindow = Math.max(0, mainWindows.indexOf(manager.getCurrentWindow()));
        snapshot.pinnedGroups.addAll(TabGroupingSettings.getInstance(project).getPinnedGroups());
        return snapshot;
    }

    /** The tabs of a window, without the preview tab and without tabs that cannot be found again by URL. */
    private static TabSnapshot.WindowTabs tabsOf(EditorWindow window) {
        TabSnapshot.WindowTabs tabs = new TabSnapshot.WindowTabs();
        for (VirtualFile file : window.getFileList()) {
            EditorComposite composite = window.getComposite(file);
            if (composite == null || composite.isPreview() || !isRestorable(file)) continue;
            tabs.tabs.add(file.getUrl());
            if (composite.isPinned()) tabs.pinnedTabs.add(file.getUrl());
            if (file.equals(window.getSelectedFile())) tabs.selectedTab = file.getUrl();
        }
        return tabs;
    }

    /** Files in a file system of the IDE, unlike those that only exist in memory, e.g. of a diff. */
    private static boolean isRestorable(VirtualFile file) {
        return file instanceof NewVirtualFile;
    }

    /**
     * The file of a saved URL, if it exists and could have been saved (see {@link #isRestorable}). A URL of another
     * file system, e.g. {@code https://} in an edited workspace file, is not even looked up, as that could already
     * reach out to the network.
     */
    private static @Nullable VirtualFile findRestorable(@NotNull VirtualFileManager files, @Nullable String url) {
        String protocol = url != null ? VirtualFileManager.extractProtocol(url) : null;
        if (protocol == null || !(files.getFileSystem(protocol) instanceof NewVirtualFileSystem)) return null;
        VirtualFile file = files.findFileByUrl(url);
        return file != null && file.isValid() && isRestorable(file) ? file : null;
    }

    /**
     * Closes all tabs and opens those of the snapshot. Files that no longer exist are skipped. The pinned groups are
     * replaced last, once the tabs are open, so that no group loses its pin because its tabs were briefly closed.
     */
    static void restore(@NotNull Project project, @NotNull TabSnapshot snapshot) {
        FileEditorManagerEx manager = FileEditorManagerEx.getInstanceEx(project);
        closeAll(manager, Math.max(1, snapshot.windows.size()));
        List<EditorWindow> windows = mainWindows(manager);
        for (int i = 0; i < snapshot.windows.size(); i++) {
            open(manager, windowAt(windows, i), snapshot.windows.get(i));
        }
        EditorWindow current = windowAt(mainWindows(manager), snapshot.currentWindow);
        if (current != null) current.setAsCurrentWindow(false);
        TabGroupingSettings.getInstance(project).setPinnedGroups(snapshot.pinnedGroups);
    }

    /**
     * Opens the tabs of the snapshot in addition to the open ones, into the windows of the main frame by index like
     * {@link #restore}, and pins its groups too. The selected tabs and the current window stay.
     */
    static void add(@NotNull Project project, @NotNull TabSnapshot snapshot) {
        FileEditorManagerEx manager = FileEditorManagerEx.getInstanceEx(project);
        EditorWindow current = manager.getCurrentWindow();
        List<EditorWindow> windows = mainWindows(manager);
        for (int i = 0; i < snapshot.windows.size(); i++) {
            EditorWindow window = windowAt(windows, i);
            VirtualFile selected = window != null ? window.getSelectedFile() : null;
            open(manager, window, snapshot.windows.get(i));
            if (selected != null && window.isFileOpen(selected)) window.setSelectedComposite(selected, false);
        }
        if (current != null) current.setAsCurrentWindow(false);
        TabGroupingSettings settings = TabGroupingSettings.getInstance(project);
        Set<String> pinnedGroups = new LinkedHashSet<>(settings.getPinnedGroups());
        pinnedGroups.addAll(snapshot.pinnedGroups);
        settings.setPinnedGroups(pinnedGroups);
    }

    /** The window at the index, or the last one if there are fewer; none if there is no window yet. */
    private static @Nullable EditorWindow windowAt(List<EditorWindow> windows, int index) {
        return windows.isEmpty() ? null : windows.get(Math.min(index, windows.size() - 1));
    }

    /**
     * Closes the tabs of all windows. The first {@code keep} windows of the main frame stay, empty, for the saved
     * tabs; the others are closed with their last tab, as usual.
     */
    private static void closeAll(FileEditorManagerEx manager, int keep) {
        List<EditorWindow> mainWindows = mainWindows(manager);
        for (EditorWindow window : manager.getWindows()) {
            int index = mainWindows.indexOf(window);
            boolean stays = index >= 0 && index < keep;
            for (VirtualFile file : window.getFileList()) window.closeFile(file, !stays);
        }
    }

    /**
     * Opens the tabs in {@code window}, or in the current window if there is none yet (no tab was ever opened), in
     * the saved order, then pins and selects them as saved.
     */
    private static void open(FileEditorManagerEx manager, @Nullable EditorWindow window, TabSnapshot.WindowTabs tabs) {
        VirtualFileManager files = VirtualFileManager.getInstance();
        if (window != null) window.setAsCurrentWindow(false);
        for (String url : tabs.tabs) {
            VirtualFile file = findRestorable(files, url);
            if (file == null) continue;
            manager.openFile(file, false, false);
            if (window == null) window = manager.getCurrentWindow();
            if (window != null && tabs.pinnedTabs.contains(url)) window.setFilePinned(file, true);
        }
        VirtualFile selected = findRestorable(files, tabs.selectedTab);
        if (window != null && selected != null && window.isFileOpen(selected)) window.setSelectedComposite(selected, false);
    }

    private static List<EditorWindow> mainWindows(FileEditorManagerEx manager) {
        return Arrays.stream(manager.getWindows()).filter(window -> !window.getOwner().isFloating()).toList();
    }
}
