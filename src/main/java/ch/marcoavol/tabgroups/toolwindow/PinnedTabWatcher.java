package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;
import java.beans.PropertyChangeListener;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reports when a tab is pinned or unpinned, wherever that is done: in the tree, in the tab bar or with a shortcut. The
 * IDE sends no event for that. It only changes a property of the component with the tab's editors, for the tab bar,
 * also while that is hidden. So the components of the open tabs are watched for property changes, and the pinned state
 * is compared after each.
 */
final class PinnedTabWatcher implements Disposable {

    private final Runnable onPinChanged;
    private final Map<JComponent, PropertyChangeListener> watched = new IdentityHashMap<>();

    /**
     * @param onPinChanged called when a watched tab is no longer pinned or unpinned as in its entry, possibly several
     *                     times until the tabs are watched again
     */
    PinnedTabWatcher(@NotNull Runnable onPinChanged) {
        this.onPinChanged = onPinChanged;
    }

    /** Watches the tabs of {@code entries} and stops watching the tabs of an earlier call. */
    void watch(@NotNull List<TabEntry> entries) {
        unwatchAll();
        for (TabEntry entry : entries) {
            EditorComposite composite = OpenTabs.compositeOf(entry);
            if (composite == null || watched.containsKey(composite.getComponent())) continue;
            PropertyChangeListener listener = event -> {
                if (composite.isPinned() != entry.pinned()) onPinChanged.run();
            };
            composite.getComponent().addPropertyChangeListener(listener);
            watched.put(composite.getComponent(), listener);
        }
    }

    private void unwatchAll() {
        watched.forEach(JComponent::removePropertyChangeListener);
        watched.clear();
    }

    @Override
    public void dispose() {
        unwatchAll();
    }
}
