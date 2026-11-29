package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.settings.TabGroupingListener;
import com.intellij.ide.ui.UISettingsListener;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileEditor.FileDocumentManagerListener;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.options.advanced.AdvancedSettingsChangeListener;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ModuleRootEvent;
import com.intellij.openapi.roots.ModuleRootListener;
import com.intellij.openapi.vcs.FileStatusListener;
import com.intellij.openapi.vcs.FileStatusManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.newvfs.BulkFileListener;
import com.intellij.openapi.vfs.newvfs.events.VFileEvent;
import com.intellij.problems.ProblemListener;
import com.intellij.util.messages.MessageBusConnection;
import org.jetbrains.annotations.NotNull;

import javax.swing.SwingUtilities;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import static ch.marcoavol.tabgroups.toolwindow.TabGroupsPanel.KEEP_PINNED_TABS_FIRST;
import static ch.marcoavol.tabgroups.toolwindow.TabGroupsPanel.REFRESH_AFTER_EDIT_DELAY_MS;
import static ch.marcoavol.tabgroups.toolwindow.TabGroupsPanel.REFRESH_DELAY_MS;

/**
 * The IDE events that change what the tool window shows, and what each of them needs: a refresh of the tree, new
 * file colours or just a repaint. Events about files that are not open are ignored.
 */
final class TabGroupsEvents {

    private final Project project;
    private final Disposable parent;
    private final Supplier<OpenTabsSnapshot> openTabs;
    private final IntConsumer scheduleRefresh;
    private final Runnable updateFileColors;
    private final Runnable repaint;

    /**
     * @param openTabs         the tabs at the last refresh
     * @param scheduleRefresh  refreshes the tree after the given delay in milliseconds
     * @param updateFileColors computes the file colours of the open tabs again
     * @param repaint          repaints the tree
     */
    private TabGroupsEvents(@NotNull Project project, @NotNull Disposable parent,
                            @NotNull Supplier<OpenTabsSnapshot> openTabs, @NotNull IntConsumer scheduleRefresh,
                            @NotNull Runnable updateFileColors, @NotNull Runnable repaint) {
        this.project = project;
        this.parent = parent;
        this.openTabs = openTabs;
        this.scheduleRefresh = scheduleRefresh;
        this.updateFileColors = updateFileColors;
        this.repaint = repaint;
    }

    /** Subscribes to the events until {@code parent} is disposed; see the constructor for the parameters. */
    static void subscribe(@NotNull Project project, @NotNull Disposable parent,
                          @NotNull Supplier<OpenTabsSnapshot> openTabs, @NotNull IntConsumer scheduleRefresh,
                          @NotNull Runnable updateFileColors, @NotNull Runnable repaint) {
        new TabGroupsEvents(project, parent, openTabs, scheduleRefresh, updateFileColors, repaint).subscribe();
    }

    private void subscribe() {
        MessageBusConnection connection = project.getMessageBus().connect(parent);
        connection.subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER, new FileEditorManagerListener() {
            @Override
            public void fileOpened(@NotNull FileEditorManager source, @NotNull VirtualFile file) {
                scheduleRefresh.accept(REFRESH_DELAY_MS);
            }

            @Override
            public void fileClosed(@NotNull FileEditorManager source, @NotNull VirtualFile file) {
                scheduleRefresh.accept(REFRESH_DELAY_MS);
            }

            @Override
            public void selectionChanged(@NotNull FileEditorManagerEvent event) {
                scheduleRefresh.accept(REFRESH_DELAY_MS);
            }
        });
        connection.subscribe(TabGroupingListener.TOPIC, () -> scheduleRefresh.accept(0));
        connection.subscribe(ModuleRootListener.TOPIC, new ModuleRootListener() {
            @Override
            public void rootsChanged(@NotNull ModuleRootEvent event) {
                scheduleRefresh.accept(REFRESH_DELAY_MS);
            }
        });
        // The VCS status decides the name colour, which is computed in the background with the other colours.
        FileStatusManager.getInstance(project).addFileStatusListener(new FileStatusListener() {
            @Override
            public void fileStatusesChanged() {
                updateFileColors.run();
            }

            @Override
            public void fileStatusChanged(@NotNull VirtualFile virtualFile) {
                if (openTabs.get().isOpen(virtualFile)) updateFileColors.run();
            }
        }, parent);
        // Files with errors get a red wavy underline, like in the tab bar.
        connection.subscribe(ProblemListener.TOPIC, new ProblemListener() {
            @Override
            public void problemsAppeared(@NotNull VirtualFile file) {
                repaint.run();
            }

            @Override
            public void problemsDisappeared(@NotNull VirtualFile file) {
                repaint.run();
            }
        });
        connection.subscribe(VirtualFileManager.VFS_CHANGES, new BulkFileListener() {
            @Override
            public void after(@NotNull List<? extends @NotNull VFileEvent> events) {
                // Renames and moves change names and groups; events about other files (e.g. a build) are ignored.
                OpenTabsSnapshot tabs = openTabs.get();
                if (events.stream().anyMatch(tabs::isAffectedBy)) scheduleRefresh.accept(REFRESH_DELAY_MS);
            }
        });
        connection.subscribe(UISettingsListener.TOPIC, settings -> scheduleRefresh.accept(REFRESH_DELAY_MS));
        connection.subscribe(AdvancedSettingsChangeListener.TOPIC, new AdvancedSettingsChangeListener() {
            @Override
            public void advancedSettingChanged(@NotNull String id, @NotNull Object oldValue, @NotNull Object newValue) {
                if (KEEP_PINNED_TABS_FIRST.equals(id)) scheduleRefresh.accept(REFRESH_DELAY_MS);
            }
        });
        // Saving clears the "modified" dot; editing sets it (see the document listener below). The renderer reads the
        // modified state when painting, so a repaint is enough.
        connection.subscribe(FileDocumentManagerListener.TOPIC, new FileDocumentManagerListener() {
            @Override
            public void afterDocumentSaved(@NotNull Document document) {
                repaintIfOpen(document);
            }

            @Override
            public void fileContentReloaded(@NotNull VirtualFile file, @NotNull Document document) {
                repaintIfOpen(document);
            }
        });

        // The multicaster reports the documents of the whole IDE; only those of open tabs matter here.
        EditorFactory.getInstance().getEventMulticaster().addDocumentListener(new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent event) {
                OpenTabsSnapshot tabs = openTabs.get();
                if (tabs.hasPreview()) {
                    // Editing may turn the preview tab into a regular one, which changes the tree.
                    if (tabs.isOpen(event.getDocument())) scheduleRefresh.accept(REFRESH_AFTER_EDIT_DELAY_MS);
                } else {
                    repaintIfOpen(event.getDocument());
                }
            }
        }, parent);
    }

    /** Repaints after the event, once the IDE has updated the file's modified state. */
    private void repaintIfOpen(@NotNull Document document) {
        if (openTabs.get().isOpen(document)) SwingUtilities.invokeLater(repaint);
    }
}
