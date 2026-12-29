package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;
import io.reactivex.subjects.UnicastSubject;

/** Main-thread, one-use handoff between boot selection and Leanback creating its first PageRow.
 * The existing source schedules network work itself. No replay cache survives consumption.
 */
final class EarlyHome<T> {
    private Object account;
    private UnicastSubject<T> rows;
    private Disposable pending;

    boolean start(Object selected, Observable<T> source) {
        if (pending != null || selected == null || source == null) return false;
        account = selected;
        rows = UnicastSubject.create();
        pending = source.subscribe(rows::onNext, rows::onError, rows::onComplete);
        return true;
    }

    Observable<T> take(Object selected) {
        if (selected == null || selected != account || pending == null) {
            cancel();
            return null;
        }
        Disposable connection = pending;
        Observable<T> result = rows.doFinally(connection::dispose);
        clear();
        return result;
    }

    void cancel() {
        if (pending != null) pending.dispose();
        clear();
    }

    private void clear() {
        pending = null;
        rows = null;
        account = null;
    }
}
