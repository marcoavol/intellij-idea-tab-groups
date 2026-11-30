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

    private static TabNamePopupLayout.Result layout(Rectangle screen, int selectionStart, int selectionEnd, int nameX,
                                                    int nameWidth) {
        return TabNamePopupLayout.compute(new TabNamePopupLayout.Input(screen, selectionStart, selectionEnd, nameX,
                nameWidth, ICON, PADDING, ACTION));
    }

    /** Grown to the left: the popup ends where the selection ends, the name in front of the action icon. */
    private static void assertGrownLeft(TabNamePopupLayout.Result result, int selectionEnd) {
        assertEquals(selectionEnd, result.x() + result.width());
        assertEquals(IN_FRONT + NAME + ACTION, result.width());
        assertNameBeforeActionIcon(result);
    }

    private static void assertNameBeforeActionIcon(TabNamePopupLayout.Result result) {
        assertEquals(result.width() - ACTION, result.nameX() + result.nameWidth());
    }

    /** Grown to the right: the popup starts where the selection starts, the name stays where it is. */
    private static void assertGrownRight(TabNamePopupLayout.Result result, int selectionStart, int nameX) {
        assertEquals(selectionStart, result.x());
        assertEquals(nameX, result.x() + result.nameX());
        assertEquals(NAME, result.nameWidth());
        assertNameBeforeActionIcon(result);
    }

    /** A name cut off only by a deep indent needs less than the selection: the popup still covers all of it. */
    public void testCoversTheWholeSelection() {
        TabNamePopupLayout.Result result = layout(SCREEN, 1658, 1902, 1800, 150);
        assertEquals(1658, result.x());
        assertEquals(1902 - 1658, result.width());
        assertNameBeforeActionIcon(result);
        assertEquals(150, result.nameWidth());
    }

    /** Also when it grows to the right, the popup covers at least the selection. */
    public void testCoversTheWholeSelectionGrowingRight() {
        TabNamePopupLayout.Result result = layout(SCREEN, 8, 652, 40, NAME);
        assertEquals(8, result.x());
        assertEquals(652 - 8, result.width());
    }

    public void testDockedRight() {
        assertGrownLeft(layout(SCREEN, 1658, 1902, 1690, NAME), 1902);
    }

    public void testDockedLeft() {
        assertGrownRight(layout(SCREEN, 8, 252, 40, NAME), 8, 40);
    }

    /**
     * Docked at the bottom, the selection is about as wide as the screen, so only a name about as wide as the screen
     * is cut off; the popup then covers the whole screen width and keeps the action icon on the screen.
     */
    public void testDockedAtTheBottom() {
        TabNamePopupLayout.Result result = layout(SCREEN, 8, 1912, 40, 1880);
        assertEquals(0, result.x());
        assertEquals(1920, result.width());
        assertNameBeforeActionIcon(result);
    }

    public void testFloatingInTheMiddle() {
        assertGrownLeft(layout(SCREEN, 900, 1144, 932, NAME), 1144);
    }

    /** A floating window too close to the left edge of the screen to grow to the left. */
    public void testFloatingNearTheLeftEdge() {
        assertGrownRight(layout(SCREEN, 100, 344, 132, NAME), 100, 132);
    }

    public void testSecondScreenOnTheLeft() {
        assertGrownLeft(layout(LEFT_SCREEN, -262, -18, -230, NAME), -18);
        assertGrownRight(layout(LEFT_SCREEN, -1912, -1668, -1880, NAME), -1912, -1880);
    }

    /** The tree is scrolled past the start of the name: growing to the right, the name starts after the icon. */
    public void testScrolledTreeGrowingRight() {
        TabNamePopupLayout.Result result = layout(SCREEN, 8, 252, -50, NAME);
        assertEquals(8, result.x());
        assertEquals(IN_FRONT, result.nameX());
        assertEquals(NAME, result.nameWidth());
    }

    /** Neither way fits: the popup ends at the right edge of the screen and shows the whole name. */
    public void testNoRoomEitherWay() {
        Rectangle screen = new Rectangle(0, 0, 1000, 800);
        TabNamePopupLayout.Result result = layout(screen, 300, 544, 332, 700);
        assertEquals(1000, result.x() + result.width());
        assertEquals(700, result.nameWidth());
        assertNameBeforeActionIcon(result);
    }

    /** Only a name wider than the screen is cut off at its end. */
    public void testNameWiderThanTheScreen() {
        TabNamePopupLayout.Result result = layout(SCREEN, 8, 1912, 40, 2000);
        assertEquals(0, result.x());
        assertEquals(1920, result.width());
        assertEquals(IN_FRONT, result.nameX());
        assertEquals(1920 - IN_FRONT - ACTION, result.nameWidth());
    }

    /** Without the file icon (Editor Tabs setting), the name follows the padding directly. */
    public void testWithoutIcon() {
        TabNamePopupLayout.Result result = TabNamePopupLayout.compute(new TabNamePopupLayout.Input(SCREEN, 1658, 1902,
                1690, NAME, 0, PADDING, ACTION));
        assertEquals(PADDING, result.nameX());
        assertEquals(1902, result.x() + result.width());
    }
}
