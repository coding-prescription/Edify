package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import io.reactivex.Observable;
import io.reactivex.subjects.PublishSubject;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class EarlyHomeTest {
    @Test public void likedMusicPrecedesMusicWithOneSubscription() {
        EarlyHome<String> home = new EarlyHome<>();
        Object account = new Object();
        AtomicInteger calls = new AtomicInteger();
        Observable<String> rows = Observable.just("liked", "music").doOnSubscribe(d -> calls.incrementAndGet());
        assertTrue(home.start(account, rows));
        assertFalse(home.start(account, rows));
        home.take(account).test().assertResult("liked", "music");
        assertNull(home.take(account));
        assertEquals(1, calls.get());
    }

    @Test public void neverExposesRowsAcrossAccounts() {
        EarlyHome<String> home = new EarlyHome<>();
        PublishSubject<String> rows = PublishSubject.create();
        assertFalse(home.start(null, rows));
        home.start(new Object(), rows);
        rows.onNext("private");
        assertNull(home.take(new Object()));
        assertFalse(rows.hasObservers());
    }

    @Test public void pauseCancelsPendingAndViewOwnsAdoptedRequest() {
        EarlyHome<String> home = new EarlyHome<>();
        Object account = new Object();
        PublishSubject<String> rows = PublishSubject.create();
        home.start(account, rows);
        home.cancel();
        assertFalse(rows.hasObservers());
        assertNull(home.take(account));
        home.start(account, rows);
        home.take(account).test().dispose();
        assertFalse(rows.hasObservers());
    }

    @Test public void networkErrorReachesNormalPresenter() {
        EarlyHome<String> home = new EarlyHome<>();
        Object account = new Object();
        home.start(account, Observable.error(new java.io.IOException()));
        home.take(account).test().assertFailure(java.io.IOException.class);
    }
}
