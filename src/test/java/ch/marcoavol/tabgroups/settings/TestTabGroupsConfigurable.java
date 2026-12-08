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
        originalTabLimit = UISettings.getInstance().getEditorTabLimit();
        component = configurable.createComponent();
        configurable.reset();
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            configurable.disposeUIResources();
            List<EditorTabOption> options = allOptions();
            for (int i = 0; i < options.size(); i++) options.get(i).set(originalValues.get(i));
            UISettings.getInstance().setEditorTabLimit(originalTabLimit);
            ChangelistTabsSettings.getInstance().setEnabled(false);
            ChangelistTabsSettings.getInstance().setMoveChoice(MoveChoice.ASK);
            OrderSettings.getInstance().loadState(new OrderSettings.State());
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
        assertEquals("the editor tab options, folders on top, pinned groups first and saving tabs per changelist",
                allOptions().size() + 3, UIUtil.findComponentsOfType(component, JBCheckBox.class).size());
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

    /** The radio button of the tab order (in the first section with it) or of the group order (in the second). */
    private JBRadioButton sorting(Sorting sorting, boolean groups) {
        String text = TabGroupsBundle.message(sorting.textKey());
        return UIUtil.findComponentsOfType(component, JBRadioButton.class).stream()
                .filter(button -> text.equals(button.getText()))
                .toList().get(groups ? 1 : 0);
    }

    public void testTabsAndGroupsAreSortedByNameWithFoldersOnTopAndPinnedGroupsFirstByDefault() {
        assertTrue(sorting(Sorting.NAME, false).isSelected());
        assertTrue(sorting(Sorting.NAME, true).isSelected());
        assertTrue(checkBox("settings.foldersAlwaysOnTop").isSelected());
        assertTrue(checkBox("settings.sortPinnedGroupsFirst").isSelected());
    }

    /** The choices of Sort By in the Project view, except Type for the groups, which have no type. */
    public void testGroupsCannotBeSortedByType() {
        String type = TabGroupsBundle.message(Sorting.TYPE.textKey());
        assertEquals(1, UIUtil.findComponentsOfType(component, JBRadioButton.class).stream()
                .filter(button -> type.equals(button.getText())).count());
    }

    public void testOrderIsThePluginsOwnSetting() {
        OrderSettings settings = OrderSettings.getInstance();
        sorting(Sorting.TYPE, false).setSelected(true);
        checkBox("settings.foldersAlwaysOnTop").setSelected(false);
        assertTrue(configurable.isModified());
        configurable.apply();
        assertEquals(Sorting.TYPE, settings.getTabSorting());
        assertFalse(settings.isFoldersOnTop());
        assertEquals(Sorting.NAME, settings.getGroupSorting());

        sorting(Sorting.OLDEST_FIRST, true).setSelected(true);
        checkBox("settings.sortPinnedGroupsFirst").setSelected(false);
        configurable.apply();
        assertEquals(Sorting.OLDEST_FIRST, settings.getGroupSorting());
        assertFalse(settings.isPinnedGroupsFirst());
        assertFalse(configurable.isModified());
    }

    /** A drag in the tree switches to the custom order while the page may be open; it shows up there. */
    public void testOrderChangedByADragShowsUp() {
        OrderSettings.getInstance().setGroupSorting(Sorting.CUSTOM);
        configurable.showChangesMadeElsewhere();
        assertTrue(sorting(Sorting.CUSTOM, true).isSelected());
        assertTrue(sorting(Sorting.NAME, false).isSelected());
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
