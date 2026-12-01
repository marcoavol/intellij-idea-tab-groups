package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.tree.WindowNumbers;
import ch.marcoavol.tabgroups.tree.WindowNumbers.Position;
import junit.framework.TestCase;

import java.util.Arrays;
import java.util.List;

public class TestWindowNumbers extends TestCase {

    private static final String DETACHED = "detached";
    private static final String OTHER_DETACHED = "other detached";

    public void testSplitsOfTheMainWindowAreItsEditors() {
        assertEquals(List.of(new Position(1, 1), new Position(1, 2)), WindowNumbers.of(Arrays.asList(null, null)));
    }

    public void testDetachedWindowsCountOnFromTheMainWindowWithoutEditorNumber() {
        assertEquals(List.of(new Position(1, 1), new Position(2, 0), new Position(3, 0)),
                WindowNumbers.of(Arrays.asList(null, DETACHED, OTHER_DETACHED)));
    }

    public void testSplitDetachedWindowNumbersItsEditors() {
        List<Position> numbers = WindowNumbers.of(Arrays.asList(null, DETACHED, DETACHED));
        assertEquals(List.of(new Position(1, 1), new Position(2, 1), new Position(2, 2)), numbers);
        assertFalse(numbers.get(0).detached());
        assertTrue(numbers.get(1).detached());
    }

    /** Without an editor window in the main window, the detached windows still start at 2. */
    public void testDetachedWindowsStartAtTwoAlsoWithoutMainWindow() {
        assertEquals(List.of(new Position(2, 0), new Position(3, 0)),
                WindowNumbers.of(Arrays.asList(DETACHED, OTHER_DETACHED)));
    }
}
