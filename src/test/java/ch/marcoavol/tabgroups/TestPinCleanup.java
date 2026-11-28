package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.tree.PinCleanup;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import junit.framework.TestCase;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class TestPinCleanup extends TestCase {

    private static final Set<String> PINNED = Set.of("|m:app");
    private static final TabEntry A = new TabEntry("a", null, null, "A.java", "app", "", false, false);
    private static final TabEntry B = new TabEntry("b", null, null, "B.java", "app", "", false, false);
    private static final TabEntry OTHER = new TabEntry("o", null, null, "O.java", "lib", "", false, false);

    private final PinCleanup cleanup = new PinCleanup();

    public void testGroupIsUnpinnedOnceItsLastTabIsClosed() {
        assertEquals(Set.of(), cleanup.update(byModule(A, B, OTHER), PINNED));
        assertEquals(Set.of(), cleanup.update(byModule(B, OTHER), PINNED));
        assertEquals(Set.of("|m:app"), cleanup.update(byModule(OTHER), PINNED));
    }

    public void testGroupThatNeverAppearedKeepsItsPin() {
        assertEquals(Set.of(), cleanup.update(byModule(OTHER), PINNED));
        assertEquals(Set.of(), cleanup.update(byModule(OTHER), PINNED));
    }

    public void testGroupKeepsItsPinWhileItsFilesAreOpenElsewhere() {
        cleanup.update(byModule(A, OTHER), PINNED);
        // The module is briefly unknown (e.g. during a build tool sync): the file moves to <no module>.
        TabEntry withoutModule = new TabEntry("a", null, null, "A.java", null, "", false, false);
        assertEquals(Set.of(), cleanup.update(byModule(withoutModule, OTHER), PINNED));
        assertEquals(Set.of(), cleanup.update(byModule(A, OTHER), PINNED));
    }

    public void testGroupKeepsItsPinWhenTheGroupingChanges() {
        cleanup.update(byModule(A, OTHER), PINNED);
        TabTreeNode flat = TabTreeBuilder.build(List.of(A, OTHER), EnumSet.noneOf(GroupingRule.class), PINNED);
        assertEquals(Set.of(), cleanup.update(flat, PINNED));
    }

    public void testOnlyPinnedGroupsAreReported() {
        cleanup.update(byModule(A, OTHER), PINNED);
        assertEquals(Set.of(), cleanup.update(byModule(A), PINNED)); // "lib" is gone but was not pinned
    }

    private static TabTreeNode byModule(TabEntry... tabs) {
        return TabTreeBuilder.build(List.of(tabs), EnumSet.of(GroupingRule.MODULE), PINNED);
    }
}
