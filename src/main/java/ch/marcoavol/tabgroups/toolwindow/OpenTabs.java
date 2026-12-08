package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.tree.TabDrop;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.WindowNumbers;
import com.intellij.ide.scratch.RootType;
import com.intellij.ide.scratch.ScratchFileService;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.FileEditorManagerKeys;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.FileTypes;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.tabs.JBTabsEx;
import com.intellij.ui.tabs.TabInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Reads the open editor tabs of a project (their labels come from {@link TabLabels}) and acts on single tabs (select,
 * close, pin, keep open, split, sort, move to another editor window). Call on the EDT.
 */
public final class OpenTabs {

    private OpenTabs() {
    }

    /**
     * Keys of the open editor windows (see {@link TabEntry#windowKey()}). Weak, so a closed window is forgotten; only
     * used on the EDT.
     */
    private static final Map<EditorWindow, String> WINDOW_KEYS = new WeakHashMap<>();
    private static int lastWindowKey;

    /**
     * All tabs of all editor windows: the splits of the main window and the detached windows. If more than one of
     * them has tabs, each tab carries the label of its editor window (see {@link WindowNumbers}).
     */
    public static @NotNull List<TabEntry> collect(@NotNull Project project) {
        ProjectFileIndex fileIndex = ProjectFileIndex.getInstance(project);
        List<EditorWindow> windows = List.of(FileEditorManagerEx.getInstanceEx(project).getWindows());
        List<WindowNumbers.Position> positions = WindowNumbers.of(windows.stream()
                .map(window -> window.getOwner().isFloating() ? window.getOwner() : null).toList());
        boolean windowLevel = windows.stream().filter(window -> !window.getFileList().isEmpty()).count() > 1;
        List<TabEntry> entries = new ArrayList<>();
        for (int i = 0; i < windows.size(); i++) {
            EditorWindow window = windows.get(i);
            String windowLabel = windowLevel ? windowLabel(positions.get(i)) : null;
            String windowKey = WINDOW_KEYS.computeIfAbsent(window, k -> String.valueOf(++lastWindowKey));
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
                        directory.separator(),
                        windowKey,
                        typeOf(file),
                        file.getTimeStamp()));
            }
        }
        return entries;
    }

    /**
     * The type of the file as the Project view sorts by it: the default extension of its file type, so that e.g.
     * {@code .htm} and {@code .html} files are together, else the name of its file type, else its own extension.
     */
    private static @NotNull String typeOf(@NotNull VirtualFile file) {
        FileType type = file.getFileType();
        if (!type.getDefaultExtension().isEmpty()) return type.getDefaultExtension();
        if (type != FileTypes.UNKNOWN) return type.getName();
        return StringUtil.toLowerCase(StringUtil.notNullize(file.getExtension()));
    }

    /** "Editor 2" for a split of the main window, "Window 2" for a detached window, "Window 2 · Editor 1" for its splits. */
    private static @NotNull String windowLabel(@NotNull WindowNumbers.Position position) {
        if (!position.detached()) return TabGroupsBundle.message("toolwindow.editorWindow", position.editor());
        return position.editor() == 0
                ? TabGroupsBundle.message("toolwindow.detachedWindow", position.window())
                : TabGroupsBundle.message("toolwindow.detachedEditorWindow", position.window(), position.editor());
    }

    /** Whether the tab's editor window is a detached window ("Open in New Window"), not part of the main window. */
    public static boolean isDetached(@NotNull TabEntry entry) {
        return entry.window() instanceof EditorWindow window && window.getOwner().isFloating();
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

    /**
     * Shows the tab in its editor window, optionally moving the focus to the editor; a detached window then also comes
     * to the front. Its editor window becomes the current one, where the IDE opens the next file.
     */
    public static void select(@NotNull TabEntry entry, boolean focusEditor) {
        if (!(entry.window() instanceof EditorWindow window) || !(entry.file() instanceof VirtualFile file)) return;
        if (window.isDisposed() || !window.isFileOpen(file)) return;
        window.setAsCurrentWindow(false);
        window.setSelectedComposite(file, focusEditor);
        if (focusEditor && window.getOwner().isFloating()) window.toFront();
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

    /**
     * Whether "Split Right/Down" can show the tab in a new editor window, as the tab bar decides it. To move it there
     * ("Split and Move"), its window must keep at least one other tab.
     */
    public static boolean canSplit(@NotNull TabEntry entry, boolean move) {
        if (!(entry.window() instanceof EditorWindow window) || !(entry.file() instanceof VirtualFile file)) return false;
        if (window.isDisposed() || !window.isFileOpen(file)) return false;
        if (!move && Boolean.TRUE.equals(file.getUserData(FileEditorManagerKeys.FORBID_TAB_SPLIT))) return false;
        return window.getTabCount() >= (move ? 2 : 1);
    }

    /**
     * Splits the tab's editor window and shows the tab in the new one, with its pinned state, as "Split Right/Down" of
     * the tab bar does for the tab it was opened on; with {@code move}, it is closed in its old window.
     *
     * @param orientation {@link javax.swing.SwingConstants#VERTICAL} for right, {@code HORIZONTAL} for down
     */
    public static void split(@NotNull TabEntry entry, int orientation, boolean move) {
        if (!canSplit(entry, move)) return;
        EditorWindow window = (EditorWindow) entry.window();
        VirtualFile file = (VirtualFile) entry.file();
        window.split(orientation, true, file, true);
        if (move) window.closeFile(file);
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

    /**
     * Puts the tab right before or after the other tab in their editor window, as dragging it in the tab bar does.
     * The order is the IDE's own, so the tab bar shows it as well and it is saved with the project.
     */
    public static void sort(@NotNull TabDrop.Sort sort) {
        if (sort.source().window() instanceof EditorWindow window && !window.isDisposed()
                && sort.target().window() == window) {
            arrange(window, sort.apply(window.getFileList()));
        }
    }

    /**
     * Moves the tabs to the other editor window, as dragging them to its tab bar does: each is closed in its own window
     * and opened in the target, unless it already is, at the place where the IDE opens new tabs, and keeps its pin. The
     * first of them is then selected, so that the next file opened from the Project view also goes to that window.
     * <p>
     * The IDE's public API opens a file in the current editor window, so the target becomes the current one first;
     * but it prefers a window that already shows the file, so the tab is closed in its own window before. A file that is
     * open in a third window goes there. As the IDE opens a file in a new window while Shift is held, call this outside
     * the event of the drop.
     */
    public static void moveTo(@NotNull Project project, @NotNull TabDrop.MoveToWindow move) {
        if (!(move.window() instanceof EditorWindow target) || target.isDisposed()) return;
        FileEditorManager manager = FileEditorManager.getInstance(project);
        VirtualFile first = null;
        for (TabEntry entry : move.entries()) {
            if (!(entry.window() instanceof EditorWindow source) || !(entry.file() instanceof VirtualFile file)
                    || source == target || source.isDisposed() || !source.isFileOpen(file)) continue;
            boolean pinned = source.isFilePinned(file);
            source.closeFile(file);
            if (!target.isFileOpen(file)) {
                target.setAsCurrentWindow(false);
                manager.openFile(file, false, false);
                if (!target.isFileOpen(file)) continue;
            }
            if (pinned) target.setFilePinned(file, true);
            if (first == null) first = file;
        }
        if (first == null) return;
        target.setAsCurrentWindow(false);
        target.setSelectedComposite(first, false);
    }

    /**
     * Makes the order of the tabs, e.g. as the tree shows them, the tab bar's own, window by window, so that it stays
     * when the tabs are no longer sorted. While <i>Sort tabs alphabetically</i> is on, the tab bar only shows its tabs
     * sorted and keeps the order they were opened in.
     */
    public static void arrange(@NotNull List<TabEntry> entries) {
        Map<EditorWindow, List<Object>> files = new LinkedHashMap<>();
        for (TabEntry entry : entries) {
            if (entry.window() instanceof EditorWindow window && !window.isDisposed()) {
                files.computeIfAbsent(window, key -> new ArrayList<>()).add(entry.file());
            }
        }
        files.forEach(OpenTabs::arrange);
    }

    /** Orders the tabs of the window like {@code files}; tabs that are not in it come last, in their order. */
    private static void arrange(@NotNull EditorWindow window, @NotNull List<?> files) {
        if (window.getTabbedPane().getTabs() instanceof JBTabsEx tabs) {
            tabs.sortTabs(Comparator.comparingInt(info -> {
                int index = files.indexOf(info.getObject());
                return index < 0 ? files.size() : index;
            }));
        }
    }

    /** Whether the tab is the one its editor window shows, as each tab bar marks its own. */
    public static boolean isShown(@NotNull TabEntry entry) {
        return entry.window() instanceof EditorWindow window && !window.isDisposed()
                && entry.file().equals(window.getSelectedFile());
    }

    /** The current editor window and its selected file. */
    public static boolean isCurrent(@NotNull Project project, @NotNull TabEntry entry) {
        EditorWindow current = FileEditorManagerEx.getInstanceEx(project).getCurrentWindow();
        return current != null && current == entry.window() && entry.file().equals(current.getSelectedFile());
    }
}
