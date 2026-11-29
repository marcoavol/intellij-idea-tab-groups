package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.ui.tabs.TabInfo;
import org.jetbrains.annotations.NotNull;

import java.beans.PropertyChangeListener;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reports when a preview tab becomes a regular tab outside the tree, e.g. by a double click in the Project view or
 * "Keep Open" in the tab bar's menu. The IDE sends no event for that: the file stays open and selected. It only
 * updates the tab's font in the tab bar (no more italics), which changes the text of the tab's {@link TabInfo},
 * also while the tab bar is hidden. The preview tabs are watched for that change, so nothing runs while there is no
 * preview tab.
 */
final class PreviewTabWatcher implements Disposable {

    private final Runnable onKeptOpen;
    private final Map<TabInfo, PropertyChangeListener> watched = new IdentityHashMap<>();

    /** @param onKeptOpen called on the EDT when a watched preview tab has become a regular tab */
    PreviewTabWatcher(@NotNull Runnable onKeptOpen) {
        this.onKeptOpen = onKeptOpen;
    }

    /** Watches the preview tabs among {@code entries} and stops watching the tabs of an earlier call. */
    void watch(@NotNull List<TabEntry> entries) {
        unwatchAll();
        for (TabEntry entry : entries) {
            if (!entry.preview()) continue;
            TabInfo info = OpenTabs.tabInfoOf(entry);
            if (info == null || watched.containsKey(info)) continue;
            PropertyChangeListener listener = event -> {
                if (!TabInfo.TEXT.equals(event.getPropertyName())) return;
                EditorComposite composite = OpenTabs.compositeOf(entry);
                if (composite == null || !composite.isPreview()) onKeptOpen.run();
            };
            info.getChangeSupport().addPropertyChangeListener(listener);
            watched.put(info, listener);
        }
    }

    /** The number of watched tabs, for tests. */
    int watchedCount() {
        return watched.size();
    }

    private void unwatchAll() {
        watched.forEach((info, listener) -> info.getChangeSupport().removePropertyChangeListener(listener));
        watched.clear();
    }

    @Override
    public void dispose() {
        unwatchAll();
    }
}
