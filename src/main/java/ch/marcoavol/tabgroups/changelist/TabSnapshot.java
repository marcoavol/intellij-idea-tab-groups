package ch.marcoavol.tabgroups.changelist;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The tabs saved for a changelist: per editor window the files by URL, in tab order, and the pinned groups. Stored in
 * the workspace file, hence the public fields. Free of IDE types so that it can be tested without a running platform.
 */
public final class TabSnapshot {

    /** The tabs of one editor window (split). */
    public static final class WindowTabs {
        /** URLs of the files, in tab order. */
        public List<String> tabs = new ArrayList<>();
        public Set<String> pinnedTabs = new LinkedHashSet<>();
        public @Nullable String selectedTab;
    }

    /** The editor windows of the main frame, in the order of the IDE; tabs of floating windows are in the first. */
    public List<WindowTabs> windows = new ArrayList<>();
    /** Index in {@link #windows} of the current editor window. */
    public int currentWindow;
    /** Pin keys of the pinned groups (see {@code TabTreeNode.getPinKey()}). */
    public Set<String> pinnedGroups = new LinkedHashSet<>();

    /**
     * Follows a file or directory that was moved or renamed: URLs of the file itself and of the files below it get
     * the new location.
     */
    void moved(@NotNull String oldUrl, @NotNull String newUrl) {
        for (WindowTabs window : windows) {
            window.tabs.replaceAll(url -> moved(url, oldUrl, newUrl));
            Set<String> pinned = new LinkedHashSet<>();
            for (String url : window.pinnedTabs) pinned.add(moved(url, oldUrl, newUrl));
            window.pinnedTabs = pinned;
            if (window.selectedTab != null) window.selectedTab = moved(window.selectedTab, oldUrl, newUrl);
        }
    }

    private static String moved(String url, String oldUrl, String newUrl) {
        if (url.equals(oldUrl)) return newUrl;
        return url.startsWith(oldUrl + "/") ? newUrl + url.substring(oldUrl.length()) : url;
    }
}
