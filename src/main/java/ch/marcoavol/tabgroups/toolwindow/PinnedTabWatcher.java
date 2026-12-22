package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.fileEditor.impl.EditorComposite;
import com.intellij.ui.tabs.impl.JBTabsImpl;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;
import java.beans.PropertyChangeListener;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Reports when a tab is pinned or unpinned, wherever that is done: in the tree, in the tab bar or with a shortcut. The
 * IDE sends no event for that. It only marks the component of the tab's editor as pinned, for the tab bar, also while
 * that is hidden. The components of the open tabs are watched for that change.
 */
final class PinnedTabWatcher implements Disposable {

    private static final String PINNED = JBTabsImpl.PINNED.toString();

    private final PropertyChangeListener listener;
    private final Set<JComponent> watched = Collections.newSetFromMap(new IdentityHashMap<>());

    /** @param onPinChanged called when a watched tab was pinned or unpinned */
    PinnedTabWatcher(@NotNull Runnable onPinChanged) {
        listener = event -> onPinChanged.run();
    }

    /** Watches the tabs of {@code entries} and stops watching the tabs of an earlier call. */
    void watch(@NotNull List<TabEntry> entries) {
        unwatchAll();
        for (TabEntry entry : entries) {
            EditorComposite composite = OpenTabs.compositeOf(entry);
            if (composite != null && watched.add(composite.getComponent())) {
                composite.getComponent().addPropertyChangeListener(PINNED, listener);
            }
        }
    }

    private void unwatchAll() {
        watched.forEach(component -> component.removePropertyChangeListener(PINNED, listener));
        watched.clear();
    }

    @Override
    public void dispose() {
        unwatchAll();
    }
}
