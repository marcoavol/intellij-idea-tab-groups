package ch.marcoavol.tabgroups.settings;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings.MoveChoice;
import com.intellij.ide.DataManager;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.options.SearchableConfigurable;
import com.intellij.openapi.options.ex.Settings;
import com.intellij.openapi.ui.panel.ComponentPanelBuilder;
import com.intellij.openapi.util.registry.Registry;
import com.intellij.ui.HyperlinkLabel;
import com.intellij.ui.JBIntSpinner;
import com.intellij.ui.TitledSeparator;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBRadioButton;
import com.intellij.ui.components.panels.VerticalLayout;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.PropertyKey;

import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.event.HierarchyEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Settings › Editor › General › Editor Tabs (Tab Groups): the IDE's editor tab settings that the tool window follows,
 * in one place (see {@link EditorTabOption}), and the plugin's own settings to save the tabs per changelist (see
 * {@link ChangelistTabsSettings}). The IDE sorts the pages there by name (after Auto Import, which is weighted first),
 * so the name puts it right below Editor Tabs. IDE-wide like those settings, and always editable, unlike the Editor
 * Tabs settings, which grey most of them out while the tab bar is hidden (<i>Tab placement: None</i>).
 */
public final class TabGroupsConfigurable implements SearchableConfigurable {

    /** Same as the {@code id} in plugin.xml. */
    private static final String ID = "ch.marcoavol.tabgroups.settings";

    /**
     * The ids of the <i>Editor Tabs</i> and <i>Advanced Settings</i> pages of the Settings dialog, which have the same
     * settings. They are not public API, but only used to find the pages; if one is not found, nothing happens. A
     * test checks that the IDE still has them.
     */
    static final String EDITOR_TABS_PAGE = "editor.preferences.tabs";
    static final List<String> PAGES_SHARING_SETTINGS = List.of(EDITOR_TABS_PAGE, "advanced.settings");

    /** The indent of the settings under their section title, as in the Kotlin UI DSL of the Editor Tabs settings. */
    private static final int INDENT = 20;
    /** The space above a section title, like the medium gap above a group in the Kotlin UI DSL. */
    private static final int SECTION_GAP = 20;

    /** The IDE's editor tab settings on this page: a change also applies to the tab bar, so it fires a UI settings change. */
    private final List<Binding<?>> editorTabSettings = new ArrayList<>();
    /** The plugin's own settings. */
    private final List<Binding<?>> changelistSettings = new ArrayList<>();
    private JPanel component;

    @Override
    public @NotNull String getId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return TabGroupsBundle.message("settings.displayName");
    }

    @Override
    public @NotNull JComponent createComponent() {
        editorTabSettings.clear();
        changelistSettings.clear();
        FormBuilder form = FormBuilder.createFormBuilder()
                .addComponent(ComponentPanelBuilder.createCommentComponent(TabGroupsBundle.message("settings.shared"), true));
        addCheckBoxes(form, "settings.group.appearance", EditorTabOption.APPEARANCE);
        addCheckBoxes(form, "settings.group.order", EditorTabOption.ORDER);
        addCheckBoxes(form, "settings.group.openingPolicy", EditorTabOption.OPENING_POLICY);
        addClosingPolicy(form);
        addChangelists(form);
        JPanel panel = form.addComponentFillVertically(new JPanel(), 0).getPanel();
        // The dialog resets a page only when it is first shown, so a change applied on the Editor Tabs page
        // afterwards would not show up here when switching back.
        panel.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && panel.isShowing()) {
                showChangesMadeElsewhere();
            }
        });
        component = panel;
        return panel;
    }

    /** Adds the section title; what is added to the form afterwards is indented below it. */
    private static @NotNull FormBuilder startSection(@NotNull FormBuilder form,
                                                     @NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String titleKey) {
        return form.setFormLeftIndent(0)
                .addComponent(new TitledSeparator(TabGroupsBundle.message(titleKey)), SECTION_GAP)
                .setFormLeftIndent(INDENT);
    }

    private void addCheckBoxes(@NotNull FormBuilder form,
                               @NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String titleKey,
                               @NotNull List<EditorTabOption> options) {
        startSection(form, titleKey);
        for (EditorTabOption option : options) {
            JBCheckBox checkBox = new JBCheckBox(TabGroupsBundle.message(option.textKey()));
            editorTabSettings.add(new Binding<>(option::get, option::set, checkBox::isSelected, checkBox::setSelected));
            form.addComponent(checkBox);
        }
    }

    /**
     * The <i>Tab limit</i> of the Closing Policy, which also applies to the tabs in the tool window, and a link to
     * the Editor Tabs page for the rest of it: which tabs to close at the limit and which tab to activate when the
     * current one is closed are not public API.
     */
    private void addClosingPolicy(@NotNull FormBuilder form) {
        UISettings ui = UISettings.getInstance();
        JBIntSpinner tabLimit = new JBIntSpinner(ui.getEditorTabLimit(), 1,
                Math.max(10, Registry.intValue("ide.max.editor.tabs", 100)));
        editorTabSettings.add(new Binding<>(ui::getEditorTabLimit, ui::setEditorTabLimit,
                tabLimit::getNumber, tabLimit::setNumber));
        HyperlinkLabel moreClosingPolicy = new HyperlinkLabel();
        moreClosingPolicy.setTextWithHyperlink(TabGroupsBundle.message("settings.moreClosingPolicy"));
        moreClosingPolicy.addHyperlinkListener(event -> showEditorTabsPage());
        startSection(form, "settings.group.closingPolicy")
                .addLabeledComponent(TabGroupsBundle.message("settings.tabLimit"), tabLimit)
                .addComponent(moreClosingPolicy);
    }

    /**
     * Whether the tabs are saved per changelist, and what happens to them when all files of a changelist are moved to
     * another one, which only matters while they are saved.
     */
    private void addChangelists(@NotNull FormBuilder form) {
        ChangelistTabsSettings settings = ChangelistTabsSettings.getInstance();
        JBCheckBox saveTabs = new JBCheckBox(TabGroupsBundle.message("settings.saveTabsPerChangelist"));
        changelistSettings.add(new Binding<>(settings::isEnabled, settings::setEnabled,
                saveTabs::isSelected, saveTabs::setSelected));

        JBLabel moveLabel = new JBLabel(TabGroupsBundle.message("settings.moveTabs"));
        JPanel moveChoices = new JPanel(new VerticalLayout(0));
        moveChoices.setBorder(JBUI.Borders.emptyLeft(INDENT));
        ButtonGroup group = new ButtonGroup();
        Map<MoveChoice, JBRadioButton> buttons = new EnumMap<>(MoveChoice.class);
        for (MoveChoice choice : MoveChoice.values()) {
            JBRadioButton button = new JBRadioButton(moveChoiceText(choice));
            group.add(button);
            moveChoices.add(button);
            buttons.put(choice, button);
        }
        moveChoices.add(ComponentPanelBuilder.createCommentComponent(
                TabGroupsBundle.message("settings.moveTabs.comment"), true));
        changelistSettings.add(new Binding<>(settings::getMoveChoice, settings::setMoveChoice,
                () -> buttons.entrySet().stream().filter(entry -> entry.getValue().isSelected())
                        .map(Map.Entry::getKey).findFirst().orElse(MoveChoice.ASK),
                choice -> buttons.get(choice).setSelected(true)));

        Runnable enableMoveChoices = () -> {
            moveLabel.setEnabled(saveTabs.isSelected());
            buttons.values().forEach(button -> button.setEnabled(saveTabs.isSelected()));
        };
        saveTabs.addItemListener(event -> enableMoveChoices.run());
        enableMoveChoices.run();

        startSection(form, "settings.group.changelists")
                .addComponent(new ComponentPanelBuilder(saveTabs)
                        .withComment(TabGroupsBundle.message("settings.saveTabsPerChangelist.comment")).createPanel())
                .addComponent(moveLabel)
                .addComponent(moveChoices);
    }

    private static @NotNull String moveChoiceText(@NotNull MoveChoice choice) {
        return switch (choice) {
            case KEEP_SEPARATE -> TabGroupsBundle.message("settings.moveTabs.keepSeparate");
            case REPLACE -> TabGroupsBundle.message("settings.moveTabs.replace");
            case ADD -> TabGroupsBundle.message("settings.moveTabs.add");
            case ASK -> TabGroupsBundle.message("settings.moveTabs.ask");
        };
    }

    private void showEditorTabsPage() {
        Settings dialog = settingsDialog();
        if (dialog != null) dialog.select(dialog.find(EDITOR_TABS_PAGE));
    }

    /** The open Settings dialog of this page, if any. */
    private @Nullable Settings settingsDialog() {
        return component == null ? null : Settings.KEY.getData(DataManager.getInstance().getDataContext(component));
    }

    @Override
    public boolean isModified() {
        return Stream.concat(editorTabSettings.stream(), changelistSettings.stream()).anyMatch(Binding::isChangedHere);
    }

    /**
     * Writes only what was changed on this page, so changes made elsewhere in the meantime are kept, e.g. on the
     * Editor Tabs page of the same dialog.
     */
    @Override
    public void apply() {
        List<Configurable> pagesToUpdate = unchangedPagesSharingSettings();
        boolean editorTabsChanged = false;
        for (Binding<?> setting : editorTabSettings) {
            editorTabsChanged |= setting.apply();
        }
        if (editorTabsChanged) {
            UISettings.getInstance().fireUISettingsChanged();
            pagesToUpdate.forEach(Configurable::reset);
        }
        changelistSettings.forEach(Binding::apply);
        reset();
    }

    /**
     * The pages of the open Settings dialog with the same settings that were already shown and have no changes of
     * their own. The dialog resets a page only when it is first shown, so after an apply here they would still show
     * the old values, and OK would write those back. Pages with changes of their own are left as they are, so
     * those changes are not lost.
     */
    private @NotNull List<Configurable> unchangedPagesSharingSettings() {
        Settings dialog = settingsDialog();
        if (dialog == null) return List.of();
        return PAGES_SHARING_SETTINGS.stream()
                .map(id -> dialog.getConfigurableWithInitializedUiComponent(id, false))
                .filter(page -> page != null && !page.isModified())
                .toList();
    }

    /** Shows the current values, also after they were changed elsewhere, e.g. in the Editor Tabs settings. */
    @Override
    public void reset() {
        editorTabSettings.forEach(Binding::reset);
        changelistSettings.forEach(Binding::reset);
    }

    /** Shows the current value of every setting not changed on this page, keeping the changes made here. */
    void showChangesMadeElsewhere() {
        editorTabSettings.forEach(Binding::showChangeMadeElsewhere);
        changelistSettings.forEach(Binding::showChangeMadeElsewhere);
    }

    @Override
    public void disposeUIResources() {
        editorTabSettings.clear();
        changelistSettings.clear();
        component = null;
    }

    /**
     * A setting and the control that shows it on this page, with the value shown at the last {@link #reset()}: the
     * setting counts as changed here only if the control no longer shows that value.
     */
    private static final class Binding<T> {
        private final Supplier<T> setting;
        private final Consumer<T> setSetting;
        private final Supplier<T> control;
        private final Consumer<T> setControl;
        private T shown;

        Binding(@NotNull Supplier<T> setting, @NotNull Consumer<T> setSetting,
                @NotNull Supplier<T> control, @NotNull Consumer<T> setControl) {
            this.setting = setting;
            this.setSetting = setSetting;
            this.control = control;
            this.setControl = setControl;
            this.shown = setting.get();
        }

        boolean isChangedHere() {
            return !Objects.equals(control.get(), shown);
        }

        /** Writes the control's value to the setting if it was changed here, and tells whether it was. */
        boolean apply() {
            if (!isChangedHere()) return false;
            setSetting.accept(control.get());
            return true;
        }

        void reset() {
            shown = setting.get();
            setControl.accept(shown);
        }

        void showChangeMadeElsewhere() {
            if (!isChangedHere()) reset();
        }
    }
}
