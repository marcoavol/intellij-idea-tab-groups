package ch.marcoavol.tabgroups.settings;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import ch.marcoavol.tabgroups.changelist.ChangelistTabsSettings;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.options.SearchableConfigurable;
import com.intellij.openapi.ui.panel.ComponentPanelBuilder;
import com.intellij.ui.TitledSeparator;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.util.ui.FormBuilder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.PropertyKey;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings › Editor › General › Editor Tabs (Tab Groups): the IDE's editor tab settings that the tool window follows,
 * in one place (see {@link EditorTabOption}), and the plugin's own setting to save the tabs per changelist (see
 * {@link ChangelistTabsSettings}). The IDE sorts the pages there by name (after Auto Import, which is weighted
 * first), so the name puts it right below Editor Tabs. IDE-wide like those settings, and always editable, unlike the
 * Editor Tabs settings, which grey most of them out while the tab bar is hidden (<i>Tab placement: None</i>).
 */
public final class TabGroupsConfigurable implements SearchableConfigurable {

    /** Same as the {@code id} in plugin.xml. */
    private static final String ID = "ch.marcoavol.tabgroups.settings";

    private final Map<EditorTabOption, JBCheckBox> checkBoxes = new LinkedHashMap<>();
    /** The values at the last {@link #reset()}, to tell what was changed on this page. */
    private final Map<EditorTabOption, Boolean> shownValues = new HashMap<>();
    private JBCheckBox saveTabsPerChangelist;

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
        checkBoxes.clear();
        shownValues.clear();
        FormBuilder form = FormBuilder.createFormBuilder()
                .addComponent(ComponentPanelBuilder.createCommentComponent(TabGroupsBundle.message("settings.shared"), true));
        addSection(form, "settings.group.appearance", EditorTabOption.APPEARANCE);
        addSection(form, "settings.group.order", EditorTabOption.ORDER);
        addSection(form, "settings.group.openingPolicy", EditorTabOption.OPENING_POLICY);
        saveTabsPerChangelist = new JBCheckBox(TabGroupsBundle.message("settings.saveTabsPerChangelist"));
        form.addComponent(new TitledSeparator(TabGroupsBundle.message("settings.group.changelists")))
                .addComponent(new ComponentPanelBuilder(saveTabsPerChangelist)
                        .withComment(TabGroupsBundle.message("settings.saveTabsPerChangelist.comment")).createPanel());
        return form.addComponentFillVertically(new JPanel(), 0).getPanel();
    }

    private void addSection(@NotNull FormBuilder form,
                            @NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String titleKey,
                            @NotNull List<EditorTabOption> options) {
        form.addComponent(new TitledSeparator(TabGroupsBundle.message(titleKey)));
        for (EditorTabOption option : options) {
            JBCheckBox checkBox = new JBCheckBox(TabGroupsBundle.message(option.textKey()));
            checkBoxes.put(option, checkBox);
            form.addComponent(checkBox);
        }
    }

    @Override
    public boolean isModified() {
        return checkBoxes.keySet().stream().anyMatch(this::isChangedHere)
                || saveTabsPerChangelist.isSelected() != ChangelistTabsSettings.getInstance().isEnabled();
    }

    /**
     * Writes only what was changed on this page, so changes made elsewhere in the meantime are kept, e.g. on the
     * Editor Tabs page of the same dialog.
     */
    @Override
    public void apply() {
        boolean editorTabsChanged = false;
        for (Map.Entry<EditorTabOption, JBCheckBox> entry : checkBoxes.entrySet()) {
            if (!isChangedHere(entry.getKey())) continue;
            entry.getKey().set(entry.getValue().isSelected());
            editorTabsChanged = true;
        }
        if (editorTabsChanged) UISettings.getInstance().fireUISettingsChanged();
        ChangelistTabsSettings.getInstance().setEnabled(saveTabsPerChangelist.isSelected());
        reset();
    }

    /** Shows the current values, also after they were changed elsewhere, e.g. in the Editor Tabs settings. */
    @Override
    public void reset() {
        checkBoxes.forEach((option, checkBox) -> {
            boolean value = option.get();
            shownValues.put(option, value);
            checkBox.setSelected(value);
        });
        saveTabsPerChangelist.setSelected(ChangelistTabsSettings.getInstance().isEnabled());
    }

    private boolean isChangedHere(@NotNull EditorTabOption option) {
        return checkBoxes.get(option).isSelected() != shownValues.getOrDefault(option, option.get());
    }

    @Override
    public void disposeUIResources() {
        checkBoxes.clear();
        shownValues.clear();
        saveTabsPerChangelist = null;
    }
}
