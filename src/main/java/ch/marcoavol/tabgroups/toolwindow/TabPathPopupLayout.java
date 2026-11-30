package ch.marcoavol.tabgroups.toolwindow;

import org.jetbrains.annotations.NotNull;

import java.awt.Rectangle;

/**
 * Where the hover popup of a row goes (see {@link TabPathPopup}). All values are in pixels on the screen, so the
 * rules are the same wherever the tool window is: docked left, right or at the bottom, floating, undocked or on
 * another monitor.
 * <ol>
 *   <li>The name stays where it is in the tree; the path goes in front of it and the popup grows to the left.
 *       The popup ends at the right end of the row, where the action icon (× or pin) is.</li>
 *   <li>A name that does not fit in front of the action icon moves left until it ends there.</li>
 *   <li>If the screen ends on the left before the path does (e.g. the tool window is docked left), it mirrors: the
 *       popup starts at the left edge of the screen with the whole path, the name moves right as far as needed and
 *       the popup grows to the right.</li>
 *   <li>Only what does not fit on the screen at all is cut off: first the start of the path, then the end of the
 *       name.</li>
 * </ol>
 */
final class TabPathPopupLayout {

    /**
     * The row in the tree and what the popup shows.
     *
     * @param screen      the screen the row is on, without task bars and menu bars
     * @param rowStart    the left end of the visible part of the row (the icon, or the left edge of the tree if
     *                    the tree is scrolled horizontally)
     * @param rowEnd      the right end of the row, at the right edge of the visible part of the tree
     * @param nameX       where the name starts in the tree; left of rowStart if the tree is scrolled
     * @param nameWidth   the width of the name
     * @param pathWidth   the width of the path in front of the name; 0 for none
     * @param padding     the space between the left edge of the popup and the path
     * @param actionWidth the space at the right end of the row for the action icon, with its gaps
     */
    record Input(@NotNull Rectangle screen, int rowStart, int rowEnd, int nameX, int nameWidth, int pathWidth,
                 int padding, int actionWidth) {
    }

    /**
     * The popup, and the path and name in it.
     *
     * @param x         the left edge of the popup on the screen
     * @param width     the width of the popup; its right end is where the action icon ends
     * @param pathX     where the path starts, from the left edge of the popup
     * @param pathWidth the width left for the path; less than its full width if its start is cut off
     * @param nameX     where the name starts, from the left edge of the popup
     * @param nameWidth the width left for the name; less than its full width if its end is cut off
     */
    record Result(int x, int width, int pathX, int pathWidth, int nameX, int nameWidth) {
    }

    private TabPathPopupLayout() {
    }

    static @NotNull Result compute(@NotNull Input in) {
        int screenStart = in.screen().x;
        int screenEnd = in.screen().x + in.screen().width;
        int textEnd = in.rowEnd() - in.actionWidth();
        int pathWidth = in.pathWidth();
        int nameWidth = in.nameWidth();

        // 1 and 2: the name stays, or ends in front of the action icon if it is too long.
        int name = Math.min(in.nameX(), textEnd - nameWidth);
        int start = Math.min(in.rowStart(), name - pathWidth - in.padding());
        // 3: not enough room on the left; start at the edge of the screen and move the name right.
        if (start < screenStart) {
            name += screenStart - start;
            start = screenStart;
        }
        // 4: still too wide for the screen; cut off the start of the path, then the end of the name. A row that
        // itself goes past the edge of the screen (a tool window partly off the screen) is left as it is.
        int overflow = name + nameWidth + in.actionWidth() - Math.max(screenEnd, in.rowEnd());
        if (overflow > 0) {
            int pathCut = Math.min(overflow, pathWidth);
            pathWidth -= pathCut;
            name -= pathCut;
            overflow -= pathCut;
            nameWidth -= Math.min(overflow, nameWidth);
        }
        int end = Math.max(in.rowEnd(), name + nameWidth + in.actionWidth());
        return new Result(start, end - start, name - pathWidth - start, pathWidth, name - start, nameWidth);
    }
}
