package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.tree.TabEntry;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.fileEditor.impl.EditorWindow;
import com.intellij.openapi.util.Disposer;
import com.intellij.ui.tabs.JBTabs;
import com.intellij.ui.tabs.TabsListener;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reports when a tab is dragged to another place in the tab bar of an editor window. The IDE sends no event for
 * that; only the tab bar tells its own listeners, also while it is hidden. The tab bars of the editor windows with
 * tabs are watched, each until its window has no more tabs.
 */
final class TabBarWatcher implements Disposable {

    private final Runnable onTabsMoved;
    private final Map<JBTabs, Disposable> watched = new IdentityHashMap<>();

    /** @param onTabsMoved called on the EDT when tabs were moved in a watched tab bar */
    TabBarWatcher(@NotNull Runnable onTabsMoved) {
        this.onTabsMoved = onTabsMoved;
    }

    /** Watches the tab bars of the editor windows of {@code entries}, and stops watching the others. */
    void watch(@NotNull List<TabEntry> entries) {
        Set<JBTabs> tabBars = Collections.newSetFromMap(new IdentityHashMap<>());
        for (TabEntry entry : entries) {
            if (entry.window() instanceof EditorWindow window && !window.isDisposed()) {
                tabBars.add(window.getTabbedPane().getTabs());
            }
        }
        watched.entrySet().removeIf(watch -> {
            if (tabBars.contains(watch.getKey())) return false;
            Disposer.dispose(watch.getValue());
            return true;
        });
        for (JBTabs tabBar : tabBars) {
            watched.computeIfAbsent(tabBar, k -> {
                Disposable watch = Disposer.newDisposable(this);
                tabBar.addListener(new TabsListener() {
                    @Override
                    public void tabsMoved() {
                        onTabsMoved.run();
                    }
                }, watch);
                return watch;
            });
        }
    }

    /** The number of watched tab bars, for tests. */
    int watchedCount() {
        return watched.size();
    }

    @Override
    public void dispose() {
        watched.clear();
    }
}
