package ch.marcoavol.tabgroups.toolwindow;

import org.jetbrains.annotations.NotNull;

import java.awt.Rectangle;

/**
 * Where the popup with the whole row goes (see {@link TabNamePopup}). All values are in pixels on the screen, so the
 * rules are the same wherever the tool window is: docked left, right or at the bottom, floating, undocked or on
 * another monitor. Like a selected row, the popup always covers the whole selection of the row; it never reaches
 * further towards the edge of the tool window than the selection does, but grows towards the middle of the screen.
 * <ol>
 *   <li>It ends where the selection ends, so the action icon (× or pin) stays where it is, and grows to the left;
 *       the name ends in front of the action icon.</li>
 *   <li>If the screen ends on the left before the popup does (e.g. the tool window is docked left), it mirrors:
 *       the popup starts where the selection starts, the icon and the name stay where they are, and it grows to
 *       the right.</li>
 *   <li>If it does not fit that way either, it ends at the right edge of the screen; only a name wider than the
 *       screen is cut off at its end.</li>
 * </ol>
 */
final class TabNamePopupLayout {

    /**
     * The row in the tree and what the popup shows.
     *
     * @param screen         the screen the row is on, without task bars and menu bars
     * @param selectionStart the left end of the selection of the row
     * @param selectionEnd   the right end of the selection of the row
     * @param nameX          where the name starts in the tree; left of the selection if the tree is scrolled
     * @param nameWidth      the width of the whole name
     * @param iconWidth      the width of the icon in front of the name, with its gap; 0 for none
     * @param padding        the space between the start of the popup and the icon
     * @param actionWidth    the space between the end of the name and the end of the selection, for the action icon
     */
    record Input(@NotNull Rectangle screen, int selectionStart, int selectionEnd, int nameX, int nameWidth,
                 int iconWidth, int padding, int actionWidth) {
    }

    /**
     * The popup, and the name in it.
     *
     * @param x         the left edge of the popup on the screen
     * @param width     the width of the popup
     * @param nameX     where the name starts, from the left edge of the popup; the icon is in front of it
     * @param nameWidth the width left for the name; less than its full width if its end is cut off
     */
    record Result(int x, int width, int nameX, int nameWidth) {
    }

    private TabNamePopupLayout() {
    }

    static @NotNull Result compute(@NotNull Input in) {
        int screenStart = in.screen().x;
        int screenEnd = in.screen().x + in.screen().width;
        int inFront = in.padding() + in.iconWidth();
        int width = inFront + in.nameWidth() + in.actionWidth();

        // 1: grow to the left from the end of the selection.
        int start = Math.min(in.selectionStart(), in.selectionEnd() - width);
        if (start >= screenStart) return endingAt(in.selectionEnd(), start, in.nameWidth(), in.actionWidth());

        // 2: grow to the right from the start of the selection; the name stays, unless the tree is scrolled past it.
        int name = Math.max(in.nameX(), in.selectionStart() + inFront);
        int end = Math.max(in.selectionEnd(), name + in.nameWidth() + in.actionWidth());
        if (end <= screenEnd) {
            return new Result(in.selectionStart(), end - in.selectionStart(), name - in.selectionStart(), in.nameWidth());
        }

        // 3: as much as the screen holds, up to its right edge.
        start = Math.max(screenStart, Math.min(in.selectionStart(), screenEnd - width));
        int nameWidth = Math.min(in.nameWidth(), screenEnd - in.actionWidth() - start - inFront);
        return endingAt(screenEnd, start, Math.max(0, nameWidth), in.actionWidth());
    }

    /** A popup from start to end with the name in front of the action icon at its end. */
    private static @NotNull Result endingAt(int end, int start, int nameWidth, int actionWidth) {
        return new Result(start, end - start, end - actionWidth - nameWidth - start, nameWidth);
    }
}
