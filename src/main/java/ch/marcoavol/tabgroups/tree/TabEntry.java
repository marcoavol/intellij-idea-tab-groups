package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One open editor tab, reduced to what the grouping needs. Kept free of IDE types so that
 * {@link TabTreeBuilder} can be tested without a running platform.
 *
 * @param file        the opened file (a {@code VirtualFile} in the IDE, anything in tests)
 * @param window      the editor window (split) that shows the tab (an {@code EditorWindow} in the IDE)
 * @param windowLabel label of the editor window, or {@code null} when there is only one window (no window level)
 * @param name        the label shown in the tree
 * @param module      module name, or {@code null} if the file belongs to no module. For library files it is the
 *                    name of the library or, for a JDK, of the Java module (e.g. {@code java.base})
 * @param directory   package / directory label relative to its root, or empty if the file sits directly in the root
 * @param preview     whether the tab is currently the preview tab
 * @param pinned      whether the tab is pinned
 * @param library     for files from an external library or SDK the name the Project view shows for it
 *                    (e.g. {@code < 18 >} or {@code Maven: org.slf4j:slf4j-api:2.0.9}), {@code null} otherwise
 */
public record TabEntry(@NotNull Object file,
                       @Nullable Object window,
                       @Nullable String windowLabel,
                       @NotNull String name,
                       @Nullable String module,
                       @NotNull String directory,
                       boolean preview,
                       boolean pinned,
                       @Nullable String library) {

    /** A tab of a project file (not from an external library). */
    public TabEntry(@NotNull Object file, @Nullable Object window, @Nullable String windowLabel, @NotNull String name,
                    @Nullable String module, @NotNull String directory, boolean preview, boolean pinned) {
        this(file, window, windowLabel, name, module, directory, preview, pinned, null);
    }
}
