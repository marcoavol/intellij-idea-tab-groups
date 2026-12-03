package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.ui.tree.ui.Control;
import com.intellij.util.ui.JBUI;
import junit.framework.TestCase;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.Component;
import java.awt.Graphics;

/**
 * The expand arrow of the groups starts as far from the left edge as the action icon ends from the right edge, with
 * any border of the tree and any place where the platform puts the arrow. The platform painter in these tests indents
 * each level by 20 pixels and puts the arrow of the groups at {@code arrow}.
 */
public class TestAlignedArrowPainter extends TestCase {

    private static final Control CONTROL = new Control() {
        @Override
        public @NotNull Icon getIcon(boolean expanded, boolean selected) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int getWidth() {
            return 16;
        }

        @Override
        public int getHeight() {
            return 16;
        }

        @Override
        public void paint(@NotNull Component c, @NotNull Graphics g, int x, int y, int width, int height,
                          boolean expanded, boolean selected) {
        }
    };

    private static Control.Painter platform(int arrow) {
        return new Control.Painter() {
            @Override
            public int getRendererOffset(@NotNull Control control, int depth, boolean leaf) {
                return depth <= 0 ? -1 : arrow + depth * 20;
            }

            @Override
            public int getControlOffset(@NotNull Control control, int depth, boolean leaf) {
                return depth <= 0 || leaf ? -1 : arrow + (depth - 1) * 20;
            }

            @Override
            public void paint(@NotNull Component c, @NotNull Graphics g, int x, int y, int width, int height,
                              @NotNull Control control, int depth, boolean leaf, boolean expanded, boolean selected) {
            }
        };
    }

    private static AlignedArrowPainter painter(int border, int arrow) {
        JPanel tree = new JPanel();
        tree.setBorder(new EmptyBorder(0, border, 0, 0));
        return new AlignedArrowPainter(tree, () -> platform(arrow));
    }

    private static int gap() {
        return JBUI.scale(ActionIcons.RIGHT_GAP);
    }

    /** Arrow at the left edge of the tree, without a border: all rows move right by the gap. */
    public void testMovesRowsRight() {
        AlignedArrowPainter painter = painter(0, 0);

        assertEquals(gap(), painter.getControlOffset(CONTROL, 1, false));
        assertEquals(gap() + 20, painter.getControlOffset(CONTROL, 2, false));
        assertEquals(gap() + 40, painter.getRendererOffset(CONTROL, 2, true));
    }

    /** The border of the tree counts: with a border of 12 pixels, the rows move only by the rest. */
    public void testCountsTheBorderOfTheTree() {
        AlignedArrowPainter painter = painter(12, 0);

        assertEquals(gap() - 12, painter.getControlOffset(CONTROL, 1, false));
        assertEquals(gap() - 12 + 20, painter.getRendererOffset(CONTROL, 1, false));
    }

    /** An arrow further right than the gap moves the rows left. */
    public void testMovesRowsLeft() {
        AlignedArrowPainter painter = painter(0, gap() + 6);

        assertEquals(gap(), painter.getControlOffset(CONTROL, 1, false));
        assertEquals(gap() + 40, painter.getRendererOffset(CONTROL, 2, true));
    }

    /** A border wider than the gap keeps the arrow at the border. */
    public void testDoesNotMoveRowsIntoTheBorder() {
        AlignedArrowPainter painter = painter(gap() + 4, 6);

        assertEquals(0, painter.getControlOffset(CONTROL, 1, false));
        assertEquals(20, painter.getRendererOffset(CONTROL, 1, false));
    }

    /** Rows and arrows that the platform does not paint stay unpainted. */
    public void testKeepsWhatThePlatformDoesNotPaint() {
        AlignedArrowPainter painter = painter(0, 0);

        assertEquals(-1, painter.getControlOffset(CONTROL, 2, true));
        assertEquals(-1, painter.getRendererOffset(CONTROL, 0, false));
    }
}
