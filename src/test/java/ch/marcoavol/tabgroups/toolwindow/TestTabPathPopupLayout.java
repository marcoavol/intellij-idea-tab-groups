package ch.marcoavol.tabgroups.toolwindow;

import junit.framework.TestCase;

import java.awt.Rectangle;

/**
 * Where the hover popup goes, for each place the tool window can be. A main screen of 1920 pixels, the tool window
 * 260 pixels wide; the name starts 40 pixels into the row (indent and icon), the action icon takes 30 pixels.
 */
public class TestTabPathPopupLayout extends TestCase {

    private static final Rectangle SCREEN = new Rectangle(0, 0, 1920, 1080);
    /** A second monitor to the left of the main one, so its coordinates are negative. */
    private static final Rectangle LEFT_SCREEN = new Rectangle(-1920, 0, 1920, 1080);
    private static final int PADDING = 6;
    private static final int ACTION = 30;

    private static TabPathPopupLayout.Result layout(Rectangle screen, int rowStart, int rowEnd, int nameX,
                                                    int nameWidth, int pathWidth) {
        return TabPathPopupLayout.compute(new TabPathPopupLayout.Input(screen, rowStart, rowEnd, nameX, nameWidth,
                pathWidth, PADDING, ACTION));
    }

    private static int nameOnScreen(TabPathPopupLayout.Result result) {
        return result.x() + result.nameX();
    }

    private static int end(TabPathPopupLayout.Result result) {
        return result.x() + result.width();
    }

    /** The path goes left of the name, which stays where it is; the popup ends where the row ends. */
    private static void assertNameStays(TabPathPopupLayout.Result result, int nameX, int rowEnd, int pathWidth) {
        assertEquals(nameX, nameOnScreen(result));
        assertEquals(rowEnd, end(result));
        assertEquals(PADDING, result.pathX());
        assertEquals(pathWidth, result.pathWidth());
        assertEquals(result.pathX() + result.pathWidth(), result.nameX());
    }

    public void testDockedRight() {
        TabPathPopupLayout.Result result = layout(SCREEN, 1650, 1910, 1690, 120, 300);
        assertNameStays(result, 1690, 1910, 300);
        assertEquals(120, result.nameWidth());
        assertEquals(1690 - 300 - PADDING, result.x());
    }

    /** A name too long for the row moves left until it ends in front of the action icon. */
    public void testDockedRightWithLongName() {
        TabPathPopupLayout.Result result = layout(SCREEN, 1650, 1910, 1690, 400, 300);
        assertEquals(1910 - ACTION, nameOnScreen(result) + result.nameWidth());
        assertEquals(400, result.nameWidth());
        assertEquals(300, result.pathWidth());
        assertEquals(PADDING, result.pathX());
        assertEquals(1910, end(result));
    }

    /** No room on the left: the popup starts at the edge of the screen and grows to the right. */
    public void testDockedLeft() {
        TabPathPopupLayout.Result result = layout(SCREEN, 50, 310, 90, 120, 300);
        assertEquals(0, result.x());
        assertEquals(PADDING, result.pathX());
        assertEquals(300, result.pathWidth());
        assertEquals(PADDING + 300, result.nameX());
        assertEquals(120, result.nameWidth());
        assertEquals(PADDING + 300 + 120 + ACTION, end(result));
    }

    public void testDockedLeftWithLongName() {
        TabPathPopupLayout.Result result = layout(SCREEN, 50, 310, 90, 400, 300);
        assertEquals(0, result.x());
        assertEquals(300, result.pathWidth());
        assertEquals(400, result.nameWidth());
        assertEquals(PADDING + 300 + 400 + ACTION, end(result));
    }

    /** Docked at the bottom, the tree is as wide as the screen and starts at its left edge, like docked left. */
    public void testDockedAtTheBottom() {
        TabPathPopupLayout.Result result = layout(SCREEN, 40, 1910, 80, 120, 300);
        assertEquals(0, result.x());
        assertEquals(PADDING + 300, result.nameX());
        assertEquals(1910, end(result));
    }

    /** A floating window in the middle of the screen behaves like a window docked on the right. */
    public void testFloating() {
        assertNameStays(layout(SCREEN, 900, 1160, 940, 120, 300), 940, 1160, 300);
    }

    /** A floating window just right of the left edge: the name moves right only as far as needed. */
    public void testFloatingNearTheLeftEdge() {
        TabPathPopupLayout.Result result = layout(SCREEN, 200, 460, 240, 120, 300);
        assertEquals(0, result.x());
        assertEquals(PADDING + 300, nameOnScreen(result));
        assertEquals(460, end(result));
    }

    public void testSecondScreenOnTheLeft() {
        assertNameStays(layout(LEFT_SCREEN, -270, -10, -230, 120, 300), -230, -10, 300);
        TabPathPopupLayout.Result dockedLeft = layout(LEFT_SCREEN, -1870, -1610, -1830, 120, 300);
        assertEquals(-1920, dockedLeft.x());
        assertEquals(-1920 + PADDING + 300, nameOnScreen(dockedLeft));
    }

    /** A path longer than the screen loses its start; the name stays whole. */
    public void testPathLongerThanTheScreen() {
        Rectangle screen = new Rectangle(0, 0, 1000, 800);
        TabPathPopupLayout.Result result = layout(screen, 50, 310, 90, 120, 1000);
        assertEquals(0, result.x());
        assertEquals(1000, end(result));
        assertEquals(120, result.nameWidth());
        assertEquals(1000 - ACTION - 120, nameOnScreen(result));
        assertEquals(1000 - ACTION - 120 - PADDING, result.pathWidth());
        assertEquals(PADDING, result.pathX());
    }

    /** A name wider than the whole screen: no path, and the end of the name is cut off. */
    public void testNameWiderThanTheScreen() {
        Rectangle screen = new Rectangle(0, 0, 1000, 800);
        TabPathPopupLayout.Result result = layout(screen, 700, 990, 740, 1500, 300);
        assertEquals(0, result.x());
        assertEquals(1000, end(result));
        assertEquals(0, result.pathWidth());
        assertEquals(PADDING, result.nameX());
        assertEquals(1000 - ACTION - PADDING, result.nameWidth());
    }

    /** A group has no path; its popup only shows a name that is cut off, moved left in front of the action icon. */
    public void testGroupWithoutPath() {
        TabPathPopupLayout.Result result = layout(SCREEN, 1650, 1910, 1690, 400, 0);
        assertEquals(0, result.pathWidth());
        assertEquals(PADDING, result.nameX());
        assertEquals(1910 - ACTION - 400, nameOnScreen(result));
        assertEquals(1910, end(result));
    }

    /** The tree is scrolled horizontally, so the name starts left of the visible part of the row; it stays there. */
    public void testScrolledTree() {
        assertNameStays(layout(SCREEN, 1650, 1910, 1600, 120, 300), 1600, 1910, 300);
    }

    /** A short path: the popup still covers the whole row, the path sits right in front of the name. */
    public void testShortPathCoversTheRow() {
        TabPathPopupLayout.Result result = layout(SCREEN, 1650, 1910, 1690, 120, 10);
        assertEquals(1650, result.x());
        assertEquals(1690, nameOnScreen(result));
        assertEquals(1690 - 10 - 1650, result.pathX());
        assertEquals(1910, end(result));
    }

    /** A tool window partly off the right edge of the screen keeps its layout; nothing is cut off. */
    public void testRowPastTheRightEdgeOfTheScreen() {
        assertNameStays(layout(SCREEN, 1800, 2060, 1840, 120, 300), 1840, 2060, 300);
    }
}
