package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import android.content.Context;
import android.util.Log;

import com.liskovsoft.mediaserviceinterfaces.ServiceManager;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.PlaylistCatalogContinuation;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalPlaylists;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import io.reactivex.Maybe;
import io.reactivex.Observable;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;

/** Loads one candidate at a time. A failed verification is a barrier, never a reason to skip ahead. */
final class CatalogPlaylistLoader {
    private static final String TAG = "EdifyCatalogContinuation";
    private static final int LOAD_TIMEOUT_SECONDS = 20;

    static final class Result {
        static final Result EMPTY = new Result(null, null, true);
        static final Result BLOCKED = new Result(null, null, false);
        final Video first;
        final FinitePlaybackQueue verifiedRemote;
        final boolean maySkip;

        Result(Video first, FinitePlaybackQueue verifiedRemote, boolean maySkip) {
            this.first = first;
            this.verifiedRemote = verifiedRemote;
            this.maySkip = maySkip;
        }
    }

    private CatalogPlaylistLoader() {}

    static Maybe<Result> start(Context context, ServiceManager service, PlaylistCatalogContinuation current) {
        return resolve(context, service, current, context.getString(R.string.edify_local_likes_untitled))
                .firstElement().timeout(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .observeOn(AndroidSchedulers.mainThread());
    }

    static Maybe<Result> next(Context context, ServiceManager service, PlaylistCatalogContinuation current) {
        String untitled = context.getString(R.string.edify_local_likes_untitled);
        return firstReachable(current, candidate -> resolve(context, service, candidate, untitled))
                .timeout(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .observeOn(AndroidSchedulers.mainThread());
    }

    static Maybe<Result> firstReachable(PlaylistCatalogContinuation current,
                                        io.reactivex.functions.Function<PlaylistCatalogContinuation, Observable<Result>> resolver) {
        List<PlaylistCatalogContinuation> remaining = new ArrayList<>();
        for (PlaylistCatalogContinuation next = current.next(); next != null; next = next.next()) remaining.add(next);
        return Observable.fromIterable(remaining)
                .concatMap(resolver)
                .filter(result -> !result.maySkip)
                .firstElement();
    }

    private static Observable<Result> resolve(Context context, ServiceManager service,
                                              PlaylistCatalogContinuation candidate, String untitled) {
        if (candidate.current().isLocal()) {
            return LocalPlaylists.get(context).observeTracks(candidate.current().localId, untitled)
                    .firstOrError().map(songs -> {
                        LocalPlaybackQueue queue = new LocalPlaybackQueue(songs);
                        if (queue.size() == 0) return Result.EMPTY;
                        Video first = queue.start(queue.idAt(0));
                        first.setCatalogContinuation(candidate);
                        return new Result(first, null, false);
                    }).toObservable();
        }
        return Observable.<Result>create(emitter -> {
            if (emitter.isDisposed()) return;
            PlaylistCatalogContinuation.Entry entry = candidate.current();
            if (entry.remoteId == null || !candidate.acceptsAccount(accountId(service))) {
                emitter.onNext(Result.BLOCKED);
            } else {
                FinitePlaylistLoader.Source source = new FinitePlaylistLoader.Source() {
                    @Override public MediaItemMetadata fromStart() {
                        return service.getMediaItemService().getMetadata(null, entry.remoteId, 0, entry.params);
                    }

                    @Override public MediaGroup nextPage(MediaGroup page) {
                        return service.getContentService().continuePlaylistGroup(page);
                    }
                };
                MediaItemMetadata seed = source.fromStart();
                PlaylistInfo info = seed == null ? null : seed.getPlaylistInfo();
                if (!candidate.acceptsAccount(accountId(service))) {
                    emitter.onNext(Result.BLOCKED);
                } else if (info != null && entry.remoteId.equals(info.getPlaylistId()) && info.getSize() == 0) {
                    emitter.onNext(Result.EMPTY);
                } else {
                    FinitePlaybackQueue queue = FinitePlaylistLoader.load(entry.remoteId, seed, source,
                            () -> emitter.isDisposed() || !candidate.acceptsAccount(accountId(service)),
                            message -> Log.i(TAG, message));
                    if (emitter.isDisposed()) return;
                    Video first = queue == null ? null : queue.first();
                    if (first == null || !candidate.acceptsAccount(accountId(service))) {
                        emitter.onNext(Result.BLOCKED);
                    } else {
                        first.setCatalogContinuation(candidate);
                        emitter.onNext(new Result(first, queue, false));
                    }
                }
            }
            emitter.onComplete();
        }).subscribeOn(Schedulers.io());
    }

    static Integer accountId(ServiceManager service) {
        Account account = service.getSignInService().getSelectedAccount();
        return account == null || account.isEmpty() ? null : account.getId();
    }
}
