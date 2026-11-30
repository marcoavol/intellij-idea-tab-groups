package ch.marcoavol.tabgroups.toolwindow;

import junit.framework.TestCase;

import java.awt.Rectangle;

/**
 * Where the popup with the whole row goes, for each place the tool window can be. A main screen of 1920 pixels and
 * a selection 244 pixels wide; in front of the name are 6 pixels of padding and an icon of 22 pixels with its gap,
 * after it 26 pixels for the action icon.
 */
public class TestTabNamePopupLayout extends TestCase {

    private static final Rectangle SCREEN = new Rectangle(0, 0, 1920, 1080);
    /** A second monitor to the left of the main one, so its coordinates are negative. */
    private static final Rectangle LEFT_SCREEN = new Rectangle(-1920, 0, 1920, 1080);
    private static final int PADDING = 6;
    private static final int ICON = 22;
    private static final int ACTION = 26;
    private static final int IN_FRONT = PADDING + ICON;
    private static final int NAME = 400;

    private static TabNamePopupLayout.Result layout(Rectangle screen, int selectionStart, int selectionEnd,
                                                    int nameWidth) {
        return TabNamePopupLayout.compute(new TabNamePopupLayout.Input(screen, selectionStart, selectionEnd,
                nameWidth, ICON, PADDING, ACTION));
    }

    /** The popup ends where the selection ends, the name in front of the action icon. */
    private static void assertEndsAtTheSelection(TabNamePopupLayout.Result result, int selectionEnd) {
        assertEquals(selectionEnd, result.x() + result.width());
        assertEquals(result.width() - ACTION, result.nameX() + result.nameWidth());
    }

    /** Grown to the left just as far as the whole name needs. */
    private static void assertGrownLeft(TabNamePopupLayout.Result result, int selectionEnd) {
        assertEndsAtTheSelection(result, selectionEnd);
        assertEquals(IN_FRONT + NAME + ACTION, result.width());
        assertEquals(NAME, result.nameWidth());
    }

    /** Grown to the left edge of the screen, where the name is cut off at its end. */
    private static void assertCutOffAtTheScreen(TabNamePopupLayout.Result result, Rectangle screen, int selectionEnd) {
        assertEndsAtTheSelection(result, selectionEnd);
        assertEquals(screen.x, result.x());
        assertEquals(IN_FRONT, result.nameX());
    }

    /** A name cut off only by a deep indent needs less than the selection: the popup still covers all of it. */
    public void testCoversTheWholeSelection() {
        TabNamePopupLayout.Result result = layout(SCREEN, 1658, 1902, 150);
        assertEndsAtTheSelection(result, 1902);
        assertEquals(1658, result.x());
        assertEquals(150, result.nameWidth());
    }

    public void testDockedRight() {
        assertGrownLeft(layout(SCREEN, 1658, 1902, NAME), 1902);
    }

    /** Docked left, the popup also grows to the left, over the tool window bar and the window edge. */
    public void testDockedLeft() {
        assertGrownLeft(layout(SCREEN, 300, 544, NAME), 544);
    }

    /** Docked left at the edge of the screen there is not enough room on the left, so the end of the name is cut off. */
    public void testDockedLeftAtTheEdgeOfTheScreen() {
        TabNamePopupLayout.Result result = layout(SCREEN, 60, 304, NAME);
        assertCutOffAtTheScreen(result, SCREEN, 304);
        assertEquals(304 - ACTION - IN_FRONT, result.nameWidth());
    }

    /** Docked at the bottom, the selection is about as wide as the screen; the popup reaches the left edge. */
    public void testDockedAtTheBottom() {
        TabNamePopupLayout.Result result = layout(SCREEN, 8, 1912, 1880);
        assertCutOffAtTheScreen(result, SCREEN, 1912);
        assertEquals(1912 - ACTION - IN_FRONT, result.nameWidth());
    }

    public void testFloatingInTheMiddle() {
        assertGrownLeft(layout(SCREEN, 900, 1144, NAME), 1144);
    }

    public void testSecondScreenOnTheLeft() {
        assertGrownLeft(layout(LEFT_SCREEN, -262, -18, NAME), -18);
        assertCutOffAtTheScreen(layout(LEFT_SCREEN, -1912, -1668, NAME), LEFT_SCREEN, -1668);
    }

    /** Without the file icon (Editor Tabs setting), the name follows the padding directly. */
    public void testWithoutIcon() {
        TabNamePopupLayout.Result result = TabNamePopupLayout.compute(new TabNamePopupLayout.Input(SCREEN, 1658, 1902,
                NAME, 0, PADDING, ACTION));
        assertEndsAtTheSelection(result, 1902);
        assertEquals(PADDING, result.nameX());
    }
}
