package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import org.junit.Test;

import static org.junit.Assert.*;

public class SearchRequestScopeTest {
    @Test
    public void olderQueriesAndReplacedViewsCannotPublish() {
        SearchRequestScope<Object> scope = new SearchRequestScope<>();
        Object view = new Object();
        long first = scope.revision();
        assertTrue(scope.accepts(first, view, view));
        assertFalse(scope.accepts(first, view, new Object()));
        scope.invalidate(true);
        assertFalse(scope.accepts(first, view, view));
        assertTrue(scope.accepts(scope.revision(), view, view));
        assertFalse(scope.accepts(scope.revision(), view, null));
    }

    @Test
    public void clearingToRecentSelectionsInvalidatesBothResultsAndPagination() {
        SearchRequestScope<Object> scope = new SearchRequestScope<>();
        Object view = new Object();
        Object group = new Object();
        long search = scope.revision();
        scope.publish(group);
        scope.invalidate(true);
        assertFalse(scope.accepts(search, view, view));
        assertFalse(scope.canContinue(group, "cursor"));
    }

    @Test
    public void onlyAnActiveGroupCanUseItsCursor() {
        SearchRequestScope<String> scope = new SearchRequestScope<>();
        String group = new String("same title");
        String other = new String("same title");
        scope.publish(group);
        assertTrue(scope.canContinue(group, "cursor"));
        assertFalse(scope.canContinue(other, "cursor"));
        assertFalse(scope.canContinue(group, ""));
        scope.exhaust(group);
        assertFalse(scope.canContinue(group, "cursor"));
    }

    @Test
    public void leavingInvalidatesCallbacksAndRetainsOnlyResumableGroups() {
        SearchRequestScope<Object> scope = new SearchRequestScope<>();
        Object view = new Object();
        Object group = new Object();
        scope.publish(group);
        long revision = scope.revision();
        scope.invalidate(false);
        assertFalse(scope.accepts(revision, view, view));
        assertTrue(scope.canContinue(group, "cursor"));
        scope.invalidate(true);
        assertFalse(scope.canContinue(group, "cursor"));
    }
}
