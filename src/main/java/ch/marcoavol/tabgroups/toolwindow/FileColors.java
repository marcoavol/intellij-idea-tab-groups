package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.colors.ColorKey;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.fileEditor.impl.EditorTabColorProvider;
import com.intellij.openapi.fileEditor.impl.EditorTabPresentationUtil;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.FileStatusManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.util.concurrency.AppExecutorUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Background and name colours of the open tabs, from the same source as the editor tabs: the
 * {@code EditorTabColorProvider}s, which include the File Colors settings with <i>Use in Editor Tabs</i>
 * (e.g. green for "Tests", yellow for "Non-Project Files", in the current theme's shades), and the VCS status. They are
 * computed in the background, as the Project view does, since matching the scopes may take a while.
 */
final class FileColors {

    /** The colours of the open files; files without one are missing. */
    private record Colors(Map<VirtualFile, Color> background, Map<VirtualFile, Color> foreground) {
    }

    private final Project project;
    private final Disposable parent;
    private final Runnable onChange;
    private Colors colors = new Colors(Map.of(), Map.of());
    /** Background colours of the groups; cleared when the tree or the colours change. */
    private final Map<TabTreeNode, Optional<Color>> groupColors = new IdentityHashMap<>();

    /** @param onChange called on the EDT when the colours have changed, to repaint the tree */
    FileColors(@NotNull Project project, @NotNull Disposable parent, @NotNull Runnable onChange) {
        this.project = project;
        this.parent = parent;
        this.onChange = onChange;
    }

    /** Computes the colours of the given tabs in the background; {@code onChange} is called if they changed. */
    void update(@NotNull List<TabEntry> entries) {
        List<VirtualFile> files = entries.stream()
                .map(TabEntry::file)
                .filter(VirtualFile.class::isInstance)
                .map(VirtualFile.class::cast)
                .distinct()
                .toList();
        ReadAction.nonBlocking(() -> {
                    Map<VirtualFile, Color> background = new HashMap<>();
                    Map<VirtualFile, Color> foreground = new HashMap<>();
                    for (VirtualFile file : files) {
                        if (!file.isValid()) continue;
                        Color color = EditorTabPresentationUtil.getEditorTabBackgroundColor(project, file);
                        if (color != null) background.put(file, color);
                        Color textColor = foregroundColor(project, file);
                        if (textColor != null) foreground.put(file, textColor);
                    }
                    return new Colors(background, foreground);
                })
                .coalesceBy(this, "fileColors")
                .expireWith(parent)
                .finishOnUiThread(ModalityState.any(), newColors -> {
                    if (newColors.equals(colors)) return;
                    colors = newColors;
                    groupColors.clear();
                    onChange.run();
                })
                .submit(AppExecutorUtil.getAppExecutorService());
    }

    /** Forgets the group colours of the previous tree. */
    void treeRebuilt() {
        groupColors.clear();
    }

    /** The name colour of the file, {@code null} while it is not known yet (see {@link #foregroundColor}). */
    @Nullable Color foregroundOf(@NotNull VirtualFile file) {
        return colors.foreground().get(file);
    }

    /** The background of a tab, or of a group whose tabs all have the same one (e.g. a library or a test package). */
    @Nullable Color backgroundOf(@NotNull TabTreeNode node) {
        if (node.getEntry() != null) return backgroundOf(node.getEntry());
        return groupColors.computeIfAbsent(node, group -> Optional.ofNullable(commonBackground(group))).orElse(null);
    }

    private @Nullable Color backgroundOf(@NotNull TabEntry entry) {
        return entry.file() instanceof VirtualFile file ? colors.background().get(file) : null;
    }

    private @Nullable Color commonBackground(@NotNull TabTreeNode group) {
        Color common = null;
        for (TabEntry entry : group.getEntries()) {
            Color color = backgroundOf(entry);
            if (color == null || (common != null && !common.equals(color))) return null;
            common = color;
        }
        return common;
    }

    /**
     * The name colour of a tab as in the tab bar: the VCS file status colour (e.g. blue for modified, green for
     * added), overridden by an {@link EditorTabColorProvider}. The providers may be slow (e.g. matching scopes), so
     * this is called in the background.
     */
    static @Nullable Color foregroundColor(@NotNull Project project, @NotNull VirtualFile file) {
        Color color = FileStatusManager.getInstance(project).getStatus(file).getColor();
        EditorColorsScheme scheme = EditorColorsManager.getInstance().getSchemeForCurrentUITheme();
        for (EditorTabColorProvider provider : EditorTabColorProvider.EP_NAME.getExtensionList()) {
            ColorKey key = provider.getEditorTabForegroundColor(project, file);
            if (key != null) {
                Color providerColor = scheme.getColor(key);
                if (providerColor != null) color = providerColor;
                break;
            }
        }
        return color;
    }
}
