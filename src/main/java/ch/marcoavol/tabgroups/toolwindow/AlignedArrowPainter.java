package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.ui.tree.ui.Control;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;
import java.awt.Component;
import java.awt.Graphics;
import java.util.function.Supplier;

/**
 * Places the expand arrow of the groups as far from the left edge of the tree as the action icon (× or pin) is from
 * its right edge (see {@link ActionIcons#RIGHT_GAP}), so that both sit equally far inside the row's background. The
 * rows of all levels move by the same amount. Where the platform puts the arrow depends on the theme (Tree.border,
 * Tree.leftChildIndent) and on compact tree indents; left of the selection, it would also make the IDE's tree start
 * the selection and hover of a group there, further left than the backgrounds of its tabs.
 */
final class AlignedArrowPainter implements Control.Painter {

    private final JComponent tree;
    private final Supplier<Control.Painter> platform;

    AlignedArrowPainter(@NotNull JComponent tree) {
        this(tree, AlignedArrowPainter::platformPainter);
    }

    AlignedArrowPainter(@NotNull JComponent tree, @NotNull Supplier<Control.Painter> platform) {
        this.tree = tree;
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

    /**
     * How far the rows move, to the left if negative: the expand arrow of the groups (depth 1) starts
     * {@link ActionIcons#RIGHT_GAP} from the left edge, but not left of the tree's border.
     */
    private int shift(@NotNull Control.Painter painter, @NotNull Control control) {
        int arrow = painter.getControlOffset(control, 1, false);
        return Math.max(-arrow, JBUI.scale(ActionIcons.RIGHT_GAP) - tree.getInsets().left - arrow);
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
