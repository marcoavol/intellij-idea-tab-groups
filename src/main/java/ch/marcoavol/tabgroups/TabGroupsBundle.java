package ch.marcoavol.tabgroups;

import com.intellij.DynamicBundle;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.PropertyKey;

/** The plugin's UI texts ({@code messages/TabGroupsBundle.properties}), also used for the action texts. */
public final class TabGroupsBundle {

    private static final String BUNDLE = "messages.TabGroupsBundle";
    private static final DynamicBundle INSTANCE = new DynamicBundle(TabGroupsBundle.class, BUNDLE);

    private TabGroupsBundle() {
    }

    public static @Nls @NotNull String message(@NotNull @PropertyKey(resourceBundle = BUNDLE) String key,
                                               Object @NotNull ... params) {
        return INSTANCE.getMessage(key, params);
    }
}
