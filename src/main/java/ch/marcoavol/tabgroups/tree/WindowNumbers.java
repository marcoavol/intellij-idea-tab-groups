package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Numbers the editor windows for their labels in the tree. The splits of the main window are its editors 1, 2, …;
 * each detached window ("Open in New Window") counts on from the main window as window 2, 3, …, and its splits, if it
 * has more than one, are its editors. Free of IDE types so that it can be tested without a running platform.
 */
public final class WindowNumbers {

    /**
     * @param window 1 for the main window, 2 and up for the detached windows in the order in which they come
     * @param editor the number among the editor windows (splits) of its window, starting at 1; 0 for a detached window
     *               that is not split, which needs no editor number
     */
    public record Position(int window, int editor) {

        public boolean detached() {
            return window > 1;
        }
    }

    private WindowNumbers() {
    }

    /**
     * @param owners for each editor window in the IDE's order, the detached window it belongs to, or {@code null} for
     *               the main window
     * @return the position of each editor window, in the same order
     */
    public static @NotNull List<Position> of(@NotNull List<?> owners) {
        Map<Object, Integer> editorCounts = new HashMap<>();
        for (Object owner : owners) editorCounts.merge(owner, 1, Integer::sum);

        Map<Object, Integer> windowNumbers = new HashMap<>();
        Map<Object, Integer> editorNumbers = new HashMap<>();
        List<Position> positions = new ArrayList<>(owners.size());
        for (Object owner : owners) {
            int window = owner == null ? 1 : windowNumbers.computeIfAbsent(owner, k -> windowNumbers.size() + 2);
            int editor = editorNumbers.merge(owner, 1, Integer::sum);
            boolean split = owner == null || editorCounts.get(owner) > 1;
            positions.add(new Position(window, split ? editor : 0));
        }
        return positions;
    }
}
