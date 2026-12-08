package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One open editor tab, reduced to what the grouping needs. Kept free of IDE types so that
 * {@link TabTreeBuilder} can be tested without a running platform. The shorter constructors are for tests.
 *
 * @param file        the opened file (a {@code VirtualFile} in the IDE, anything in tests)
 * @param window      the editor window (split) that shows the tab (an {@code EditorWindow} in the IDE)
 * @param windowLabel label of the editor window, or {@code null} when only one window has tabs (no window level)
 * @param name        the label shown in the tree: the tab bar's title of the file (e.g. {@code build.gradle.kts (app)})
 * @param module      module name, or {@code null} if the file belongs to no module
 * @param directory   package / directory label relative to its root, or empty if the file sits directly in the root
 * @param preview     whether the tab is currently the preview tab
 * @param pinned      whether the tab is pinned
 * @param area        for files outside the modules, the top-level node of the Project view that shows them
 *                    (see {@link Area});
 *                    {@code null} for module files and for files the Project view does not show
 * @param directorySeparator separator of the levels in {@code directory}: {@code '.'} for packages, {@code '/'} for
 *                    directories; used to nest the directory groups unless "Flatten View" is on
 * @param windowKey   identity of the editor window for the tree state: unlike {@code windowLabel}, it stays the same
 *                    while the window is open, also when another window closes and the labels move up
 * @param type        the file's type as the Project view sorts by it, e.g. {@code html} for {@code .htm} files
 * @param modified    the file's modification time, as the Project view sorts by it
 */
public record TabEntry(@NotNull Object file,
                       @Nullable Object window,
                       @Nullable String windowLabel,
                       @NotNull String name,
                       @Nullable String module,
                       @NotNull String directory,
                       boolean preview,
                       boolean pinned,
                       @Nullable Area area,
                       char directorySeparator,
                       @Nullable String windowKey,
                       @NotNull String type,
                       long modified) {

    /** A tab whose editor window is identified by its label, with no type and modification time to sort by. */
    public TabEntry(@NotNull Object file, @Nullable Object window, @Nullable String windowLabel, @NotNull String name,
                    @Nullable String module, @NotNull String directory, boolean preview, boolean pinned,
                    @Nullable Area area, char directorySeparator) {
        this(file, window, windowLabel, name, module, directory, preview, pinned, area, directorySeparator, windowLabel,
                "", 0);
    }

    /** A tab whose directory is a package ({@code '.'} as separator). */
    public TabEntry(@NotNull Object file, @Nullable Object window, @Nullable String windowLabel, @NotNull String name,
                    @Nullable String module, @NotNull String directory, boolean preview, boolean pinned,
                    @Nullable Area area) {
        this(file, window, windowLabel, name, module, directory, preview, pinned, area, '.');
    }

    /** A tab of a module file or of a file the Project view does not show, whose directory is a package. */
    public TabEntry(@NotNull Object file, @Nullable Object window, @Nullable String windowLabel, @NotNull String name,
                    @Nullable String module, @NotNull String directory, boolean preview, boolean pinned) {
        this(file, window, windowLabel, name, module, directory, preview, pinned, null);
    }
}
