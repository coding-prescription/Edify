package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Tracks callbacks and cursors owned by the current search. */
final class SearchRequestScope<G> {
    private final Set<G> available = Collections.newSetFromMap(new IdentityHashMap<>());
    private long revision;

    long revision() {
        return revision;
    }

    boolean accepts(long revision, Object submittingView, Object currentView) {
        return submittingView != null && submittingView == currentView && this.revision == revision;
    }

    void invalidate(boolean clearGroups) {
        revision++;
        if (clearGroups) available.clear();
    }

    void publish(G group) {
        available.add(group);
    }

    void exhaust(G group) {
        available.remove(group);
    }

    boolean canContinue(G group, String cursor) {
        return cursor != null && !cursor.isEmpty() && available.contains(group);
    }
}
