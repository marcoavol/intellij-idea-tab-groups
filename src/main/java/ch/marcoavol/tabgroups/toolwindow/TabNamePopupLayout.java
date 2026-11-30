package ch.marcoavol.tabgroups.toolwindow;

import org.jetbrains.annotations.NotNull;

import java.awt.Rectangle;

/**
 * Where the popup with the whole row goes (see {@link TabNamePopup}). All values are in pixels on the screen, so the
 * rule is the same wherever the tool window is: docked left, right or at the bottom, floating, undocked or on another
 * monitor. Like a selected row, the popup covers at least the whole selection of the row. It ends where the
 * selection ends, so the action icon (× or pin) stays where it is, and grows to the left, past the left edge of the
 * tool window if the name needs it; the name ends in front of the action icon. Only where the screen ends on the
 * left is the name cut off at its end.
 */
final class TabNamePopupLayout {

    /**
     * The row in the tree and what the popup shows.
     *
     * @param screen         the screen the row is on, without task bars and menu bars
     * @param selectionStart the left end of the selection of the row
     * @param selectionEnd   the right end of the selection of the row
     * @param nameWidth      the width of the whole name
     * @param iconWidth      the width of the icon in front of the name, with its gap; 0 for none
     * @param padding        the space between the start of the popup and the icon
     * @param actionWidth    the space between the end of the name and the end of the selection, for the action icon
     */
    record Input(@NotNull Rectangle screen, int selectionStart, int selectionEnd, int nameWidth, int iconWidth,
                 int padding, int actionWidth) {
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
        int inFront = in.padding() + in.iconWidth();
        int nameEnd = in.selectionEnd() - in.actionWidth();
        int start = Math.max(in.screen().x, Math.min(in.selectionStart(), nameEnd - in.nameWidth() - inFront));
        int nameWidth = Math.max(0, Math.min(in.nameWidth(), nameEnd - start - inFront));
        return new Result(start, in.selectionEnd() - start, nameEnd - nameWidth - start, nameWidth);
    }
}
