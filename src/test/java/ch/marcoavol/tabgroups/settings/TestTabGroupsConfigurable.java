package ch.marcoavol.tabgroups.settings;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings.MoveChoice;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.options.advanced.AdvancedSettings;
import com.intellij.openapi.options.ex.ConfigurableExtensionPointUtil;
import com.intellij.openapi.options.ex.ConfigurableVisitor;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.JBIntSpinner;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBRadioButton;
import com.intellij.util.ui.UIUtil;

import javax.swing.JComponent;
import java.util.List;
import java.util.stream.Stream;

/** The settings page shows and changes the IDE's own editor tab settings, not copies of them. */
public class TestTabGroupsConfigurable extends BasePlatformTestCase {

    private final TabGroupsConfigurable configurable = new TabGroupsConfigurable();
    private List<Boolean> originalValues;
    private boolean originalAlwaysKeepSorted;
    private int originalTabLimit;
    private JComponent component;

    private static List<EditorTabOption> allOptions() {
        return Stream.of(EditorTabOption.APPEARANCE, EditorTabOption.ORDER, EditorTabOption.OPENING_POLICY)
                .flatMap(List::stream).toList();
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        originalValues = allOptions().stream().map(EditorTabOption::get).toList();
        UISettings settings = UISettings.getInstance();
        originalAlwaysKeepSorted = settings.getAlwaysKeepTabsAlphabeticallySorted();
        originalTabLimit = settings.getEditorTabLimit();
        component = configurable.createComponent();
        configurable.reset();
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            configurable.disposeUIResources();
            List<EditorTabOption> options = allOptions();
            for (int i = 0; i < options.size(); i++) options.get(i).set(originalValues.get(i));
            UISettings settings = UISettings.getInstance();
            settings.setAlwaysKeepTabsAlphabeticallySorted(originalAlwaysKeepSorted);
            settings.setEditorTabLimit(originalTabLimit);
            ChangelistTabsSettings.getInstance().setEnabled(false);
            ChangelistTabsSettings.getInstance().setMoveChoice(MoveChoice.ASK);
            GroupOrderSettings.getInstance().setSorting(GroupSorting.PROJECT_TREE);
            GroupOrderSettings.getInstance().setPinnedFirst(true);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private JBCheckBox checkBox(String textKey) {
        String text = TabGroupsBundle.message(textKey);
        return UIUtil.findComponentsOfType(component, JBCheckBox.class).stream()
                .filter(checkBox -> text.equals(checkBox.getText()))
                .findFirst().orElseThrow();
    }

    private JBRadioButton radioButton(String textKey) {
        String text = TabGroupsBundle.message(textKey);
        return UIUtil.findComponentsOfType(component, JBRadioButton.class).stream()
                .filter(button -> text.equals(button.getText()))
                .findFirst().orElseThrow();
    }

    private JBIntSpinner tabLimit() {
        return UIUtil.findComponentsOfType(component, JBIntSpinner.class).getFirst();
    }

    public void testShowsEveryOption() {
        assertEquals("the editor tab options, pinned groups first and saving tabs per changelist",
                allOptions().size() + 2, UIUtil.findComponentsOfType(component, JBCheckBox.class).size());
        for (EditorTabOption option : allOptions()) {
            assertEquals(option.textKey(), option.get(), checkBox(option.textKey()).isSelected());
        }
        assertFalse(configurable.isModified());
    }

    public void testApplyWritesTheIdeSettings() {
        UISettings settings = UISettings.getInstance();
        boolean icon = settings.getShowFileIconInTabs();
        checkBox("settings.showFileIcon").setSelected(!icon);
        assertTrue(configurable.isModified());

        configurable.apply();
        assertEquals(!icon, settings.getShowFileIconInTabs());
        assertFalse(configurable.isModified());
    }

    /** "Show file extension" is the inverse of the IDE's "hide known extension". */
    public void testShowFileExtensionIsTheInverseOfHidingIt() {
        UISettings settings = UISettings.getInstance();
        settings.setHideKnownExtensionInTabs(true);
        configurable.reset();
        assertFalse(checkBox("settings.showFileExtension").isSelected());

        checkBox("settings.showFileExtension").setSelected(true);
        configurable.apply();
        assertFalse(settings.getHideKnownExtensionInTabs());
    }

    public void testKeepPinnedTabsFirstIsTheAdvancedSetting() {
        boolean keepFirst = AdvancedSettings.getBoolean(EditorTabOption.KEEP_PINNED_TABS_FIRST);
        checkBox("settings.sortPinnedTabsFirst").setSelected(!keepFirst);
        configurable.apply();
        assertEquals(!keepFirst, AdvancedSettings.getBoolean(EditorTabOption.KEEP_PINNED_TABS_FIRST));
    }

    public void testPreferTabInInactiveSplitIsTheAdvancedSetting() {
        boolean prefer = AdvancedSettings.getBoolean(EditorTabOption.OPEN_IN_INACTIVE_SPLIT);
        try {
            checkBox("settings.preferTabInInactiveSplit").setSelected(!prefer);
            configurable.apply();
            assertEquals(!prefer, AdvancedSettings.getBoolean(EditorTabOption.OPEN_IN_INACTIVE_SPLIT));
        } finally {
            AdvancedSettings.setBoolean(EditorTabOption.OPEN_IN_INACTIVE_SPLIT, prefer);
        }
    }

    /** Like the Editor Tabs settings: "Always keep sorted" needs sorting, so it is turned off with it. */
    public void testTurningSortingOffAlsoTurnsOffAlwaysKeepSorted() {
        UISettings settings = UISettings.getInstance();
        settings.setSortTabsAlphabetically(true);
        settings.setAlwaysKeepTabsAlphabeticallySorted(true);
        configurable.reset();

        checkBox("settings.sortTabsAlphabetically").setSelected(false);
        configurable.apply();
        assertFalse(settings.getSortTabsAlphabetically());
        assertFalse(settings.getAlwaysKeepTabsAlphabeticallySorted());
    }

    /** A change made elsewhere, e.g. in the Editor Tabs settings, shows up when the page is reset. */
    public void testResetShowsChangesMadeElsewhere() {
        UISettings settings = UISettings.getInstance();
        boolean preview = settings.getOpenInPreviewTabIfPossible();
        settings.setOpenInPreviewTabIfPossible(!preview);
        assertFalse("changed elsewhere, not on the page", configurable.isModified());

        configurable.reset();
        assertEquals(!preview, checkBox("settings.enablePreviewTab").isSelected());
        assertFalse(configurable.isModified());
    }

    /**
     * When the page is shown again, e.g. after <i>Enable preview tab</i> was applied on the Editor Tabs page of the
     * same dialog, it shows the new values, but keeps what was changed on it.
     */
    public void testShowingThePageAgainShowsChangesMadeElsewhere() {
        UISettings settings = UISettings.getInstance();
        boolean preview = settings.getOpenInPreviewTabIfPossible();
        boolean icon = settings.getShowFileIconInTabs();
        checkBox("settings.showFileIcon").setSelected(!icon);
        settings.setOpenInPreviewTabIfPossible(!preview); // elsewhere

        configurable.showChangesMadeElsewhere();
        assertEquals(!preview, checkBox("settings.enablePreviewTab").isSelected());
        assertEquals("changed here, so kept", !icon, checkBox("settings.showFileIcon").isSelected());
        assertTrue(configurable.isModified());
    }

    /** Apply writes only what was changed on the page, so a change made elsewhere meanwhile is kept. */
    public void testApplyKeepsChangesMadeElsewhere() {
        UISettings settings = UISettings.getInstance();
        boolean tooltips = settings.getShowTabsTooltips();
        boolean icon = settings.getShowFileIconInTabs();
        settings.setShowTabsTooltips(!tooltips); // elsewhere, after the page was reset
        checkBox("settings.showFileIcon").setSelected(!icon);

        configurable.apply();
        assertEquals(!tooltips, settings.getShowTabsTooltips());
        assertEquals(!icon, settings.getShowFileIconInTabs());
    }

    public void testSavingTabsPerChangelistIsThePluginsOwnSetting() {
        ChangelistTabsSettings settings = ChangelistTabsSettings.getInstance();
        assertFalse(checkBox("settings.saveTabsPerChangelist").isSelected());

        checkBox("settings.saveTabsPerChangelist").setSelected(true);
        assertTrue(configurable.isModified());
        configurable.apply();
        assertTrue(settings.isEnabled());
        assertFalse(configurable.isModified());
    }

    public void testWhatHappensToMovedTabsIsAskedByDefault() {
        ChangelistTabsSettings settings = ChangelistTabsSettings.getInstance();
        assertEquals(MoveChoice.ASK, settings.getMoveChoice());
        assertTrue(radioButton("settings.moveTabs.ask").isSelected());

        radioButton("settings.moveTabs.replace").setSelected(true);
        assertFalse("the other choices are deselected", radioButton("settings.moveTabs.ask").isSelected());
        assertTrue(configurable.isModified());
        configurable.apply();
        assertEquals(MoveChoice.REPLACE, settings.getMoveChoice());
        assertFalse(configurable.isModified());
    }

    /** The choice only matters while the tabs are saved per changelist. */
    public void testWhatHappensToMovedTabsCanOnlyBeChosenWhileTabsAreSavedPerChangelist() {
        assertFalse(radioButton("settings.moveTabs.add").isEnabled());
        checkBox("settings.saveTabsPerChangelist").setSelected(true);
        assertTrue(radioButton("settings.moveTabs.add").isEnabled());
    }

    public void testGroupsAreInProjectTreeOrderWithPinnedOnesFirstByDefault() {
        assertTrue(radioButton("settings.groupOrder.projectTree").isSelected());
        assertTrue(checkBox("settings.sortPinnedGroupsFirst").isSelected());
    }

    public void testGroupOrderIsThePluginsOwnSetting() {
        GroupOrderSettings settings = GroupOrderSettings.getInstance();
        radioButton("settings.groupOrder.alphabetical").setSelected(true);
        checkBox("settings.sortPinnedGroupsFirst").setSelected(false);
        assertTrue(configurable.isModified());

        configurable.apply();
        assertEquals(GroupSorting.ALPHABETICAL, settings.getSorting());
        assertFalse(settings.isPinnedFirst());
        assertFalse(configurable.isModified());
    }

    /** A drag in the tree switches to manual order while the page may be open; it shows up there. */
    public void testGroupOrderChangedByADragShowsUp() {
        GroupOrderSettings.getInstance().setSorting(GroupSorting.MANUAL);
        configurable.showChangesMadeElsewhere();
        assertTrue(radioButton("settings.groupOrder.manual").isSelected());
        assertFalse(configurable.isModified());
    }

    public void testTabLimitIsTheIdeSetting() {
        UISettings settings = UISettings.getInstance();
        assertEquals(settings.getEditorTabLimit(), tabLimit().getNumber());

        tabLimit().setNumber(settings.getEditorTabLimit() + 1);
        assertTrue(configurable.isModified());
        configurable.apply();
        assertEquals(originalTabLimit + 1, settings.getEditorTabLimit());
        assertFalse(configurable.isModified());
    }

    /**
     * The pages updated after an apply are found by their ids, which are not public API: this fails if the IDE no
     * longer has a page with one of them, as the Settings dialog finds them.
     */
    public void testTheIdeHasThePagesSharingTheSettings() {
        var groups = List.of(ConfigurableExtensionPointUtil.getConfigurableGroup(getProject(), true));
        for (String id : TabGroupsConfigurable.PAGES_SHARING_SETTINGS) {
            assertNotNull(id, ConfigurableVisitor.findById(id, groups));
        }
    }
}
