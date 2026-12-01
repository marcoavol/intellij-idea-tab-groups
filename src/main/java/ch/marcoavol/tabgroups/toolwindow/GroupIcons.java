package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.Area;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import com.intellij.icons.AllIcons;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;
import java.util.List;

/** The icons of the group nodes, as the Project view shows modules, packages and directories. */
final class GroupIcons {

    private GroupIcons() {
    }

    static Icon of(@NotNull TabTreeNode node) {
        return switch (node.getKind()) {
            case WINDOW -> OpenTabs.isDetached(node.getEntries().get(0))
                    ? AllIcons.Actions.MoveToWindow : AllIcons.Actions.SplitVertically;
            case MODULE -> moduleIcon(node);
            default -> directoryIcon(node);
        };
    }

    /**
     * The icon of a directory group, as in the Project view: the package icon for packages of the project's source
     * roots, the folder icon for other directories (e.g. {@code .idea} or scratch folders) and for library packages.
     */
    private static Icon directoryIcon(TabTreeNode node) {
        List<TabEntry> entries = node.getEntries();
        boolean projectPackage = !entries.isEmpty() && entries.stream()
                .allMatch(entry -> entry.directorySeparator() == '.' && entry.area() == null);
        return projectPackage ? AllIcons.Nodes.Package : AllIcons.Nodes.Folder;
    }

    /** A module of the project, or an area such as "External Libraries" with its icon in the Project view. */
    private static Icon moduleIcon(TabTreeNode node) {
        Area area = TabTreeBuilder.areaOf(node);
        if (area == null) return AllIcons.Nodes.Module;
        return switch (area) {
            case EXTERNAL_LIBRARIES -> AllIcons.Nodes.PpLibFolder;
            case SCRATCHES_AND_CONSOLES -> AllIcons.Scope.Scratches;
        };
    }
}
