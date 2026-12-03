package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.ui.tree.ui.Control;
import org.jetbrains.annotations.NotNull;

import java.awt.Component;
import java.awt.Graphics;
import java.util.function.Supplier;

/**
 * Moves the rows of the tree to the right as far as needed for the expand arrow of the groups to start no further left
 * than the selection of the tabs. The IDE's tree starts the selection and the hover of a row at its expand arrow if
 * that is further left; some themes (Tree.leftChildIndent) and compact tree indents place the arrow there.
 * Then the background of a group stuck out on the left of those of its tabs, and the arrow out of the file colours.
 * Where the arrow already starts right of the selection, as in the default themes, nothing moves.
 */
final class SelectionAlignedPainter implements Control.Painter {

    private final Supplier<Control.Painter> platform;

    SelectionAlignedPainter() {
        this(SelectionAlignedPainter::platformPainter);
    }

    SelectionAlignedPainter(@NotNull Supplier<Control.Painter> platform) {
        this.platform = platform;
    }

    @Override
    public int getRendererOffset(@NotNull Control control, int depth, boolean leaf) {
        Control.Painter painter = platform.get();
        int offset = painter.getRendererOffset(control, depth, leaf);
        return offset < 0 ? offset : offset + shift(painter, control);
    }

    @Override
    public int getControlOffset(@NotNull Control control, int depth, boolean leaf) {
        Control.Painter painter = platform.get();
        int offset = painter.getControlOffset(control, depth, leaf);
        return offset < 0 ? offset : offset + shift(painter, control);
    }

    @Override
    public void paint(@NotNull Component c, @NotNull Graphics g, int x, int y, int width, int height,
                      @NotNull Control control, int depth, boolean leaf, boolean expanded, boolean selected) {
        Control.Painter painter = platform.get();
        int shift = shift(painter, control);
        painter.paint(c, g, x + shift, y, width - shift, height, control, depth, leaf, expanded, selected);
    }

    /** How far the rows move: the expand arrow of the groups (depth 1) starts where the selection does. */
    private static int shift(@NotNull Control.Painter painter, @NotNull Control control) {
        return Math.max(0, TabGroupsTree.selectionOffset() - painter.getControlOffset(control, 1, false));
    }

    /**
     * The painter the IDE uses for trees without one of their own, as DefaultTreeUI picks it, read on every call so
     * that a change of the settings applies at once. The experimental registry keys ide.tree.painter.* are left out.
     */
    private static @NotNull Control.Painter platformPainter() {
        Application application = ApplicationManager.getApplication();
        Control.Painter painter = application != null ? application.getUserData(Control.Painter.KEY) : null;
        if (painter != null) return painter;
        UISettings settings = UISettings.getInstanceOrNull();
        return settings != null && settings.getCompactTreeIndents() ? Control.Painter.COMPACT : Control.Painter.DEFAULT;
    }
}
