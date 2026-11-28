package ch.marcoavol.tabgroups.settings;

import com.intellij.util.messages.Topic;

/** Project-level notification that the enabled {@link GroupingRule}s or the pinned groups changed. */
public interface TabGroupingListener {

    @Topic.ProjectLevel
    Topic<TabGroupingListener> TOPIC = new Topic<>(TabGroupingListener.class, Topic.BroadcastDirection.NONE);

    void groupingChanged();
}
