package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.ui.tree.ui.Control;
import junit.framework.TestCase;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;
import java.awt.Component;
import java.awt.Graphics;

/**
 * The rows move right just as far as the expand arrow of the groups needs to start where the selection does. The
 * platform painter in these tests indents each level by 20 pixels; its arrow of the groups is at {@code arrow}.
 */
public class TestSelectionAlignedPainter extends TestCase {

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

    /** An arrow left of the selection moves all rows by the difference. */
    public void testMovesRowsWhenTheArrowIsLeftOfTheSelection() {
        int arrow = TabGroupsTree.selectionOffset() - 8;
        SelectionAlignedPainter painter = new SelectionAlignedPainter(() -> platform(arrow));

        assertEquals(TabGroupsTree.selectionOffset(), painter.getControlOffset(CONTROL, 1, false));
        assertEquals(TabGroupsTree.selectionOffset() + 20, painter.getControlOffset(CONTROL, 2, false));
        assertEquals(arrow + 20 + 8, painter.getRendererOffset(CONTROL, 1, false));
        assertEquals(arrow + 40 + 8, painter.getRendererOffset(CONTROL, 2, true));
    }

    /** An arrow right of the selection, as in the default themes, leaves the rows where they are. */
    public void testKeepsRowsWhenTheArrowIsRightOfTheSelection() {
        int arrow = TabGroupsTree.selectionOffset() + 4;
        SelectionAlignedPainter painter = new SelectionAlignedPainter(() -> platform(arrow));

        assertEquals(arrow, painter.getControlOffset(CONTROL, 1, false));
        assertEquals(arrow + 40, painter.getRendererOffset(CONTROL, 2, true));
    }

    /** Rows and arrows that the platform does not paint stay unpainted. */
    public void testKeepsWhatThePlatformDoesNotPaint() {
        SelectionAlignedPainter painter = new SelectionAlignedPainter(() -> platform(0));

        assertEquals(-1, painter.getControlOffset(CONTROL, 2, true));
        assertEquals(-1, painter.getRendererOffset(CONTROL, 0, false));
    }
}
