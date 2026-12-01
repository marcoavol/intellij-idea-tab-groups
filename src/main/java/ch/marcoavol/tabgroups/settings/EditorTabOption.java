package ch.marcoavol.tabgroups.settings;

import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.options.advanced.AdvancedSettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.PropertyKey;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * An IDE setting of the editor tabs that the Tab Groups tool window follows, shown on its settings page
 * ({@link TabGroupsConfigurable}). It is read and written in place, so the page and Settings › Editor › General ›
 * Editor Tabs (or Advanced Settings) always show the same value, and a change applies to the tab bar as well.
 *
 * @param textKey the checkbox text in {@code TabGroupsBundle}
 */
public record EditorTabOption(@NotNull @PropertyKey(resourceBundle = "messages.TabGroupsBundle") String textKey,
                              @NotNull BooleanSupplier getter, @NotNull Consumer<Boolean> setter) {

    /** <i>Keep pinned tabs on the left</i> in Settings › Advanced Settings › Editor Tabs. */
    public static final String KEEP_PINNED_TABS_FIRST = "editor.keep.pinned.tabs.on.left";

    static final List<EditorTabOption> APPEARANCE = List.of(
            new EditorTabOption("settings.showFileIcon",
                    () -> ui().getShowFileIconInTabs(), value -> ui().setShowFileIconInTabs(value)),
            new EditorTabOption("settings.showFileExtension",
                    () -> !ui().getHideKnownExtensionInTabs(), value -> ui().setHideKnownExtensionInTabs(!value)),
            new EditorTabOption("settings.showDirectoryForNonUniqueFileNames",
                    () -> ui().getShowDirectoryForNonUniqueFilenames(),
                    value -> ui().setShowDirectoryForNonUniqueFilenames(value)),
            new EditorTabOption("settings.markModified",
                    () -> ui().getMarkModifiedTabsWithAsterisk(), value -> ui().setMarkModifiedTabsWithAsterisk(value)),
            new EditorTabOption("settings.showFullPathOnHover",
                    () -> ui().getShowTabsTooltips(), value -> ui().setShowTabsTooltips(value)));

    static final List<EditorTabOption> ORDER = List.of(
            new EditorTabOption("settings.sortTabsAlphabetically",
                    () -> ui().getSortTabsAlphabetically(), EditorTabOption::setSortTabsAlphabetically),
            new EditorTabOption("settings.keepPinnedTabsFirst",
                    () -> AdvancedSettings.getBoolean(KEEP_PINNED_TABS_FIRST),
                    value -> AdvancedSettings.setBoolean(KEEP_PINNED_TABS_FIRST, value)));

    static final List<EditorTabOption> OPENING_POLICY = List.of(
            new EditorTabOption("settings.enablePreviewTab",
                    () -> ui().getOpenInPreviewTabIfPossible(), value -> ui().setOpenInPreviewTabIfPossible(value)));

    boolean get() {
        return getter.getAsBoolean();
    }

    void set(boolean value) {
        setter.accept(value);
    }

    private static UISettings ui() {
        return UISettings.getInstance();
    }

    /** Like the Editor Tabs settings: turning sorting off also turns off <i>Always keep sorted</i>, which needs it. */
    private static void setSortTabsAlphabetically(boolean value) {
        ui().setSortTabsAlphabetically(value);
        if (!value) ui().setAlwaysKeepTabsAlphabeticallySorted(false);
    }
}
