package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.settings.GroupingRule;
import ch.marcoavol.tabgroups.settings.Sorting;
import ch.marcoavol.tabgroups.tree.Area;
import ch.marcoavol.tabgroups.tree.GroupOrder;
import ch.marcoavol.tabgroups.tree.TabEntry;
import ch.marcoavol.tabgroups.tree.TabOrder;
import ch.marcoavol.tabgroups.tree.TabTreeBuilder;
import ch.marcoavol.tabgroups.tree.TabTreeNode;
import junit.framework.TestCase;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class TestTabTreeBuilder extends TestCase {

    private static final List<TabEntry> TABS = List.of(
            new TabEntry("1", null, null, "Zeta.java", "app", "com.example.ui", false, false),
            new TabEntry("2", null, null, "Alpha.java", "app", "com.example.ui", true, false),
            new TabEntry("3", null, null, "Main.kt", "app", "com.example", false, false),
            new TabEntry("4", null, null, "build.gradle.kts", "app", "", false, false),
            new TabEntry("5", null, null, "Util.py", "lib", "tools", false, false),
            new TabEntry("6", null, null, "notes.md", null, "docs", false, false));

    public void testNoRulesGivesFlatSortedList() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.noneOf(GroupingRule.class));
        assertEquals("[Alpha.java, build.gradle.kts, Main.kt, notes.md, Util.py, Zeta.java]", labels(root));
        assertTrue(root.getChildren().stream().allMatch(n -> n.getKind() == TabTreeNode.Kind.FILE));
    }

    public void testGroupByModule() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE));
        assertEquals("[app, lib, " + TabTreeBuilder.NO_MODULE + "]", labels(root));
        assertEquals("[Alpha.java, build.gradle.kts, Main.kt, Zeta.java]", labels(root.getChildren().get(0)));
        assertEquals(4, root.getChildren().get(0).getFileCount());
    }

    public void testGroupByDirectoryKeepsRootFilesUngrouped() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.PACKAGE, GroupingRule.FLATTEN));
        assertEquals("[com.example, com.example.ui, tools, docs, build.gradle.kts]", labels(root)); // no module last
        assertEquals(TabTreeNode.Kind.DIRECTORY, root.getChildren().get(0).getKind());
        assertEquals("[Alpha.java, Zeta.java]", labels(root.getChildren().get(1)));
    }

    public void testGroupByModuleAndDirectory() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.allOf(GroupingRule.class));
        TabTreeNode app = root.getChildren().get(0);
        assertEquals("app", app.getLabel());
        assertEquals("[com.example, com.example.ui, build.gradle.kts]", labels(app));
        assertEquals("[Main.kt]", labels(app.getChildren().get(0)));

        TabTreeNode noModule = root.getChildren().get(2);
        assertEquals("[docs]", labels(noModule));
        assertEquals("[notes.md]", labels(noModule.getChildren().get(0)));
    }

    public void testSameDirectoryInDifferentModulesIsSeparate() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", null, null, "A.java", "m1", "pkg", false, false),
                new TabEntry("b", null, null, "B.java", "m2", "pkg", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.allOf(GroupingRule.class));
        assertEquals("[A.java]", labels(root.getChildren().get(0).getChildren().get(0)));
        assertEquals("[B.java]", labels(root.getChildren().get(1).getChildren().get(0)));
    }

    public void testPreviewFlagIsKept() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.noneOf(GroupingRule.class));
        TabEntry alpha = root.getChildren().get(0).getEntry();
        assertNotNull(alpha);
        assertTrue(alpha.preview());
    }

    public void testNumbersInNamesAreSortedNaturally() {
        List<TabEntry> tabs = List.of(
                new TabEntry("10", null, null, "File10.java", "m", "", false, false),
                new TabEntry("2", null, null, "File2.java", "m", "", false, false),
                new TabEntry("1", null, null, "file1.java", "m", "", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.noneOf(GroupingRule.class));
        assertEquals("[file1.java, File2.java, File10.java]", labels(root));
    }

    public void testPinnedTabsComeFirst() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", null, null, "A.java", "m", "", false, false),
                new TabEntry("z", null, null, "Z.java", "m", "", false, true));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.noneOf(GroupingRule.class));
        assertEquals("[Z.java, A.java]", labels(root));
    }

    public void testSplitEditorsGetOneGroupPerWindowInGivenOrder() {
        List<TabEntry> tabs = List.of(
                new TabEntry("b", "w2", "Editor 2", "B.java", "m", "pkg", false, false),
                new TabEntry("a", "w1", "Editor 1", "A.java", "m", "pkg", false, false),
                new TabEntry("a", "w2", "Editor 2", "A.java", "m", "pkg", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE));
        assertEquals("[Editor 2, Editor 1]", labels(root));
        assertEquals(TabTreeNode.Kind.WINDOW, root.getChildren().get(0).getKind());
        assertEquals("[A.java, B.java]", labels(root.getChildren().get(0).getChildren().get(0)));
        assertEquals(1, root.getChildren().get(1).getFileCount());
    }

    public void testGroupEntriesAreInTreeOrder() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE));
        List<String> names = root.getChildren().get(0).getEntries().stream().map(TabEntry::name).toList();
        assertEquals(List.of("Alpha.java", "build.gradle.kts", "Main.kt", "Zeta.java"), names);
    }

    private static final Area LIBS = Area.EXTERNAL_LIBRARIES;
    private static final Area SCRATCHES = Area.SCRATCHES_AND_CONSOLES;

    private static final List<TabEntry> WITH_AREAS = List.of(
            new TabEntry("1", null, null, "String.java", null, "java.lang", false, false, LIBS),
            new TabEntry("2", null, null, "Logger.class", null, "org.slf4j", false, false, LIBS),
            new TabEntry("3", null, null, "module-info.java", null, "", false, false, LIBS),
            new TabEntry("4", null, null, "CSV.groovy", null, "Extensions/data", false, false, SCRATCHES),
            new TabEntry("5", null, null, "notes.md", null, "/tmp", false, false),
            new TabEntry("6", null, null, "Main.java", "app", "a.lang", false, false),
            new TabEntry("7", null, null, "build.gradle.kts", "app", "", false, false));

    public void testAreasAreModuleGroupsAfterModulesAndBeforeNoModule() {
        TabTreeNode root = TabTreeBuilder.build(WITH_AREAS, EnumSet.of(GroupingRule.MODULE));
        assertEquals("[app, " + LIBS.label() + ", " + SCRATCHES.label() + ", " + TabTreeBuilder.NO_MODULE + "]", labels(root));
        assertNull(TabTreeBuilder.areaOf(root.getChildren().get(0)));
        assertEquals(LIBS, TabTreeBuilder.areaOf(root.getChildren().get(1)));
        assertEquals(SCRATCHES, TabTreeBuilder.areaOf(root.getChildren().get(2)));
        assertNull(TabTreeBuilder.areaOf(root.getChildren().get(3)));
        assertEquals(3, root.getChildren().get(1).getFileCount());
    }

    /** Like the tab bar: tabs of libraries and scratches are not put after the project's tabs. */
    public void testFlatListIsSortedByNameOnly() {
        TabTreeNode root = TabTreeBuilder.build(WITH_AREAS, EnumSet.noneOf(GroupingRule.class));
        assertEquals("[build.gradle.kts, CSV.groovy, Logger.class, Main.java, module-info.java, notes.md, String.java]",
                labels(root));
    }

    public void testAreaDirectoriesComeAfterProjectOnesAndNoModuleLastWhenGroupingByDirectoryOnly() {
        TabTreeNode root = TabTreeBuilder.build(WITH_AREAS, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals("[a.lang, Extensions/data, java.lang, org.slf4j, /tmp, build.gradle.kts, module-info.java]",
                labels(root));
    }

    public void testAreaPackageDoesNotMergeWithProjectPackageOfSameName() {
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "String.java", null, "java.lang", false, false, LIBS),
                new TabEntry("2", null, null, "Mine.java", "app", "java.lang", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals("[java.lang, java.lang]", labels(root));
        assertEquals("[Mine.java]", labels(root.getChildren().get(0)));
        assertEquals("[String.java]", labels(root.getChildren().get(1)));
    }

    public void testAreaGroupsCanBePinned() {
        TabTreeNode root = TabTreeBuilder.build(WITH_AREAS, EnumSet.of(GroupingRule.MODULE), Set.of("|a:" + SCRATCHES.label()));
        assertEquals("[" + SCRATCHES.label() + ", app, " + LIBS.label() + ", " + TabTreeBuilder.NO_MODULE + "]", labels(root));
    }

    public void testPinKeysNameModuleAndDirectoryButNotWindow() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", "w1", "Editor 1", "A.java", "app", "pkg", false, false),
                new TabEntry("b", "w2", "Editor 2", "B.java", "app", "pkg", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.allOf(GroupingRule.class));
        TabTreeNode window = root.getChildren().get(0);
        assertNull(window.getPinKey());
        TabTreeNode module = window.getChildren().get(0);
        TabTreeNode directory = module.getChildren().get(0);
        assertEquals("|m:app", module.getPinKey());
        assertEquals("|m:app|d:pkg", directory.getPinKey());
        assertEquals(Set.of("|m:app", "|m:app|d:pkg"), root.getPinKeys());
    }

    public void testPinnedGroupsComeFirstInEveryWindow() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", "w1", "Editor 1", "A.java", "alpha", "", false, false),
                new TabEntry("z", "w1", "Editor 1", "Z.java", "zeta", "", false, false),
                new TabEntry("y", "w2", "Editor 2", "Y.java", "zeta", "", false, false),
                new TabEntry("b", "w2", "Editor 2", "B.java", "alpha", "", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE), Set.of("|m:zeta"));
        for (TabTreeNode window : root.getChildren()) {
            assertEquals("[zeta, alpha]", labels(window));
            assertTrue(window.getChildren().get(0).isPinned());
            assertFalse(window.getChildren().get(1).isPinned());
        }
    }

    public void testPinnedGroupComesFirstButStillAfterGroupsBeforeTabs() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.PACKAGE, GroupingRule.FLATTEN),
                Set.of("|d:tools"));
        assertEquals("[tools, com.example, com.example.ui, docs, build.gradle.kts]", labels(root));
    }

    public void testPinningAGroupDoesNotPinItsTabs() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE), Set.of("|m:lib"));
        TabTreeNode lib = root.getChildren().get(0);
        assertEquals("lib", lib.getLabel());
        assertFalse(lib.getEntries().get(0).pinned());
    }

    public void testClosableEntriesSkipPinnedTabsAndPinnedSubgroups() {
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "A.java", "app", "pkg.a", false, false),
                new TabEntry("2", null, null, "P.java", "app", "pkg.a", false, true),
                new TabEntry("3", null, null, "B.java", "app", "pkg.b", false, false),
                new TabEntry("4", null, null, "C.java", "app", "", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.allOf(GroupingRule.class), Set.of("|m:app|d:pkg.b"));
        TabTreeNode app = root.getChildren().get(0);
        assertEquals("[pkg.b, pkg.a, C.java]", labels(app));
        assertEquals(List.of("A.java", "C.java"), names(app.getClosableEntries()));

        // Closing a pinned group directly closes its tabs.
        TabTreeNode pinned = app.getChildren().get(0);
        assertTrue(pinned.isPinned());
        assertEquals(List.of("B.java"), names(pinned.getClosableEntries()));
    }

    private static List<String> names(List<TabEntry> entries) {
        return entries.stream().map(TabEntry::name).toList();
    }

    public void testPackagesAreNestedAndMiddleLevelsWithoutTabsCompacted() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE));
        TabTreeNode app = root.getChildren().get(0);
        // "com" holds no tab of its own, so it is compacted into "com.example", which holds Main.kt and "ui".
        assertEquals("[com.example, build.gradle.kts]", labels(app));
        TabTreeNode example = app.getChildren().get(0);
        assertEquals("[ui, Main.kt]", labels(example));
        assertEquals("|m:app|d:com.example", example.getPinKey());
        assertEquals("|m:app|d:com.example.ui", example.getChildren().get(0).getPinKey());
        assertEquals(3, example.getFileCount());
    }

    public void testNestedSubpackageComesBeforeTheTabsOfItsParent() {
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "ClassPackage1.java", "app", "package1", false, false),
                new TabEntry("2", null, null, "ClassPackage11.java", "app", "package1.package11", false, false),
                new TabEntry("3", null, null, "ClassPackage2.java", "app", "package2", false, false));
        TabTreeNode nested = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals("[package1, package2]", labels(nested));
        assertEquals("[package11, ClassPackage1.java]", labels(nested.getChildren().get(0)));

        TabTreeNode flat = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.PACKAGE, GroupingRule.FLATTEN));
        assertEquals("[package1, package1.package11, package2]", labels(flat));
        // The same group has the same key in both views, so it stays pinned when "Flatten View" is switched.
        assertEquals(flat.getChildren().get(1).getPinKey(), nested.getChildren().get(0).getChildren().get(0).getPinKey());
    }

    public void testDirectoriesAreNestedBySlashAndKeepDotsInNames() {
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "SUM.groovy", null, "Extensions/Database Tools and SQL/data/aggregators",
                        false, false, SCRATCHES, '/'),
                new TabEntry("2", null, null, "CSV.groovy", null, "Extensions/Database Tools and SQL/data/extractors",
                        false, false, SCRATCHES, '/'),
                new TabEntry("3", null, null, "config.xml", "app", ".idea", false, false, null, '/'),
                new TabEntry("4", null, null, "notes.md", null, "/tmp/x", false, false, null, '/'));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE));
        assertEquals("[.idea]", labels(root.getChildren().get(0)));
        TabTreeNode scratches = root.getChildren().get(1);
        assertEquals("[Extensions/Database Tools and SQL/data]", labels(scratches));
        assertEquals("[aggregators, extractors]", labels(scratches.getChildren().get(0)));
        assertEquals("[/tmp/x]", labels(root.getChildren().get(2)));
    }

    public void testPinnedMiddleLevelIsNotCompacted() {
        List<TabEntry> tabs = List.of(new TabEntry("1", null, null, "A.java", "app", "com.example", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE, GroupingRule.PACKAGE),
                Set.of("|m:app|d:com"));
        TabTreeNode com = root.getChildren().get(0).getChildren().get(0);
        assertEquals("com", com.getLabel());
        assertTrue(com.isPinned());
        assertEquals("[example]", labels(com));
    }

    public void testNoTabsGiveAnEmptyRoot() {
        TabTreeNode root = TabTreeBuilder.build(List.of(), EnumSet.allOf(GroupingRule.class));
        assertEquals(TabTreeNode.Kind.ROOT, root.getKind());
        assertTrue(root.getChildren().isEmpty());
        assertEquals(0, root.getFileCount());
    }

    public void testFlattenViewAloneDoesNotGroup() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.FLATTEN));
        assertEquals(labels(TabTreeBuilder.build(TABS, EnumSet.noneOf(GroupingRule.class))), labels(root));
    }

    public void testFilesWithoutModuleCanBePinnedAsAGroup() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE),
                Set.of("|m:" + TabTreeBuilder.NO_MODULE));
        assertEquals("[" + TabTreeBuilder.NO_MODULE + ", app, lib]", labels(root));
        assertTrue(root.getChildren().get(0).isPinned());
    }

    public void testPinKeyOfAGroupThatIsNotOpenChangesNothing() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE), Set.of("|m:gone"));
        assertEquals("[app, lib, " + TabTreeBuilder.NO_MODULE + "]", labels(root));
        assertTrue(root.getChildren().stream().noneMatch(TabTreeNode::isPinned));
    }

    public void testWindowGroupsAreNotPinnable() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", "w1", "Editor 1", "A.java", "m", "pkg", false, false),
                new TabEntry("b", "w2", "Editor 2", "B.java", "m", "pkg", false, false));
        TabTreeNode root = TabTreeBuilder.build(tabs, EnumSet.noneOf(GroupingRule.class));
        assertEquals("[Editor 1, Editor 2]", labels(root));
        assertNull(root.getChildren().get(0).getPinKey());
        assertEquals("[A.java]", labels(root.getChildren().get(0)));
    }

    public void testSameNameInTwoDirectoriesStaysTwoTabs() {
        List<TabEntry> tabs = List.of(
                new TabEntry("1", null, null, "index.ts", "web", "src/a", false, false, null, '/'),
                new TabEntry("2", null, null, "index.ts", "web", "src/b", false, false, null, '/'));
        TabTreeNode flat = TabTreeBuilder.build(tabs, EnumSet.noneOf(GroupingRule.class));
        assertEquals(2, flat.getFileCount());
        TabTreeNode grouped = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.PACKAGE));
        assertEquals("[src]", labels(grouped));
        assertEquals("[a, b]", labels(grouped.getChildren().get(0)));
    }

    public void testWithoutAlphabeticalSortTabsKeepTabBarOrderButGroupsAreSortedByName() {
        TabOrder tabBarOrder = new TabOrder(Sorting.CUSTOM, true, true);
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE), Set.of(), tabBarOrder);
        assertEquals("[app, lib, " + TabTreeBuilder.NO_MODULE + "]", labels(root));
        assertEquals("[Zeta.java, Alpha.java, Main.kt, build.gradle.kts]", labels(root.getChildren().get(0)));

        TabTreeNode byPackage = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.PACKAGE, GroupingRule.FLATTEN),
                Set.of(), tabBarOrder);
        assertEquals("[com.example, com.example.ui, tools, docs, build.gradle.kts]", labels(byPackage));
        assertEquals("[Zeta.java, Alpha.java]", labels(byPackage.getChildren().get(1)));
    }

    public void testWithoutAlphabeticalSortTheFlatListKeepsTabBarOrder() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.noneOf(GroupingRule.class), Set.of(),
                new TabOrder(Sorting.CUSTOM, true, true));
        assertEquals("[Zeta.java, Alpha.java, Main.kt, build.gradle.kts, Util.py, notes.md]", labels(root));
    }

    public void testPinnedTabsComeFirstOnlyIfKeptOnTheLeft() {
        List<TabEntry> tabs = List.of(
                new TabEntry("b", null, null, "B.java", "m", "", false, false),
                new TabEntry("z", null, null, "Z.java", "m", "", false, true),
                new TabEntry("a", null, null, "A.java", "m", "", false, false));
        Set<GroupingRule> none = EnumSet.noneOf(GroupingRule.class);
        assertEquals("[A.java, B.java, Z.java]", labels(TabTreeBuilder.build(tabs, none, Set.of(), new TabOrder(Sorting.NAME, false, true))));
        assertEquals("[Z.java, B.java, A.java]", labels(TabTreeBuilder.build(tabs, none, Set.of(), new TabOrder(Sorting.CUSTOM, true, true))));
        assertEquals("[B.java, Z.java, A.java]", labels(TabTreeBuilder.build(tabs, none, Set.of(), new TabOrder(Sorting.CUSTOM, false, true))));
    }

    public void testPinnedGroupsComeFirstAlsoWithoutPinnedTabsFirst() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.of(GroupingRule.MODULE), Set.of("|m:lib"),
                new TabOrder(Sorting.NAME, false, true));
        assertEquals("[lib, app, " + TabTreeBuilder.NO_MODULE + "]", labels(root));
    }

    /** The modules "zeta" and "app" and the area "External Libraries". */
    private static final List<TabEntry> MODULES_AND_LIBRARIES = List.of(
            new TabEntry("z", null, null, "Z.java", "zeta", "", false, false),
            new TabEntry("s", null, null, "String.java", null, "java.lang", false, false, LIBS),
            new TabEntry("a", null, null, "A.java", "app", "", false, false));

    private static TabTreeNode byModule(Set<String> pinnedGroups, GroupOrder groupOrder) {
        return TabTreeBuilder.build(MODULES_AND_LIBRARIES, EnumSet.of(GroupingRule.MODULE), pinnedGroups,
                TabOrder.DEFAULT, groupOrder);
    }

    public void testGroupsByNamePutAreasAfterTheProjectsGroups() {
        assertEquals("[app, zeta, " + LIBS.label() + "]", labels(byModule(Set.of(), GroupOrder.DEFAULT)));
    }

    public void testCustomGroupsKeepTheirOrderAndNewOnesComeLastByName() {
        GroupOrder custom = new GroupOrder(Sorting.CUSTOM, true, List.of("|m:zeta", "|m:gone", "|m:app"));
        assertEquals("[zeta, app, " + LIBS.label() + "]", labels(byModule(Set.of(), custom)));

        GroupOrder libsFirst = new GroupOrder(Sorting.CUSTOM, true, List.of("|a:" + LIBS.label()));
        assertEquals("[" + LIBS.label() + ", app, zeta]", labels(byModule(Set.of(), libsFirst)));
    }

    public void testCustomOrderAppliesToTheGroupsOnEveryLevel() {
        GroupOrder custom = new GroupOrder(Sorting.CUSTOM, true,
                List.of("|m:app|d:com.example.ui", "|m:app", "|m:app|d:com.example"));
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.allOf(GroupingRule.class), Set.of(), TabOrder.DEFAULT,
                custom);
        assertEquals("[app, lib, " + TabTreeBuilder.NO_MODULE + "]", labels(root));
        assertEquals("[com.example.ui, com.example, build.gradle.kts]", labels(root.getChildren().get(0)));
    }

    public void testPinnedGroupsComeFirstOnlyIfSortedFirst() {
        Set<String> pinned = Set.of("|m:zeta");
        assertEquals("[zeta, app, " + LIBS.label() + "]", labels(byModule(pinned, GroupOrder.DEFAULT)));
        GroupOrder notFirst = new GroupOrder(Sorting.NAME, false, List.of());
        assertEquals("[app, zeta, " + LIBS.label() + "]", labels(byModule(pinned, notFirst)));
    }

    public void testPinKeysAreInTreeOrder() {
        TabTreeNode root = TabTreeBuilder.build(TABS, EnumSet.allOf(GroupingRule.class));
        assertEquals(List.of("|m:app", "|m:app|d:com.example", "|m:app|d:com.example.ui", "|m:lib", "|m:lib|d:tools",
                "|m:" + TabTreeBuilder.NO_MODULE, "|m:" + TabTreeBuilder.NO_MODULE + "|d:docs"),
                List.copyOf(root.getPinKeys()));
    }

    /** Tabs in module "m" and its package "pkg", with types and modification times. */
    private static final List<TabEntry> TYPED = List.of(
            typed("b.txt", "", "txt", 3),
            typed("a.xml", "", "xml", 1),
            typed("c.txt", "", "txt", 2),
            typed("d.java", "pkg", "java", 5));

    private static TabEntry typed(String name, String directory, String type, long modified) {
        return new TabEntry(name, null, null, name, "m", directory, false, false, null, '.', null, type, modified);
    }

    private static TabTreeNode byPackage(TabOrder tabOrder, GroupOrder groupOrder) {
        return TabTreeBuilder.build(TYPED, EnumSet.of(GroupingRule.PACKAGE), Set.of(), tabOrder, groupOrder);
    }

    public void testTabsAreSortedByTypeThenByName() {
        TabTreeNode root = byPackage(new TabOrder(Sorting.TYPE, true, true), GroupOrder.DEFAULT);
        assertEquals("[pkg, b.txt, c.txt, a.xml]", labels(root));
    }

    public void testTabsAreSortedByModificationTime() {
        assertEquals("[pkg, b.txt, c.txt, a.xml]",
                labels(byPackage(new TabOrder(Sorting.NEWEST_FIRST, true, true), GroupOrder.DEFAULT)));
        assertEquals("[pkg, a.xml, c.txt, b.txt]",
                labels(byPackage(new TabOrder(Sorting.OLDEST_FIRST, true, true), GroupOrder.DEFAULT)));
    }

    public void testWithoutFoldersOnTopTabsComeBeforeTheGroups() {
        TabTreeNode root = byPackage(new TabOrder(Sorting.NAME, true, false), GroupOrder.DEFAULT);
        assertEquals("[a.xml, b.txt, c.txt, pkg]", labels(root));
    }

    public void testGroupsAreSortedByTheirTabChangedLast() {
        List<TabEntry> tabs = List.of(
                new TabEntry("a", null, null, "A.java", "app", "", false, false, null, '.', null, "java", 1),
                new TabEntry("z1", null, null, "Z1.java", "zeta", "", false, false, null, '.', null, "java", 2),
                new TabEntry("z2", null, null, "Z2.java", "zeta", "", false, false, null, '.', null, "java", 9),
                new TabEntry("l", null, null, "L.java", "lib", "", false, false, null, '.', null, "java", 5));
        TabTreeNode newest = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE), Set.of(), TabOrder.DEFAULT,
                new GroupOrder(Sorting.NEWEST_FIRST, true, List.of()));
        assertEquals("[zeta, lib, app]", labels(newest));
        TabTreeNode oldest = TabTreeBuilder.build(tabs, EnumSet.of(GroupingRule.MODULE), Set.of(), TabOrder.DEFAULT,
                new GroupOrder(Sorting.OLDEST_FIRST, true, List.of()));
        assertEquals("[app, lib, zeta]", labels(oldest));
    }

    private static String labels(TabTreeNode node) {
        return node.getChildren().stream().map(TabTreeNode::getLabel).collect(Collectors.joining(", ", "[", "]"));
    }
}
