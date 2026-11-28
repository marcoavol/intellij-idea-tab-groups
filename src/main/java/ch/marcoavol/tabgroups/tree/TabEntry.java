package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One open editor tab, reduced to what the grouping needs. Kept free of IDE types so that
 * {@link TabTreeBuilder} can be tested without a running platform.
 *
 * @param file      the opened file (a {@code VirtualFile} in the IDE, anything in tests)
 * @param name      the label shown in the tree
 * @param module    module name, or {@code null} if the file belongs to no module
 * @param directory package / directory label relative to its root, or empty if the file sits directly in the root
 * @param preview   whether the tab is currently the preview tab
 */
public record TabEntry(@NotNull Object file,
                       @NotNull String name,
                       @Nullable String module,
                       @NotNull String directory,
                       boolean preview) {
}
