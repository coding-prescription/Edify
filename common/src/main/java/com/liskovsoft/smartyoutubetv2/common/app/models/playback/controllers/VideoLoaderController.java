package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import android.os.Build.VERSION;
import android.os.SystemClock;

import com.liskovsoft.mediaserviceinterfaces.MediaItemService;
import com.liskovsoft.mediaserviceinterfaces.ServiceManager;
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.PlaylistCatalogContinuation;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.VideoActionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.Random;

import io.reactivex.disposables.Disposable;

public class VideoLoaderController extends BasePlayerController {
    private static final String TAG = VideoLoaderController.class.getSimpleName();
    private static final String PLAYLIST_TAG = "EdifyFinitePlaylist";
    private static final long PLAYLIST_RETRY_DELAY_MS = 30_000;
    public static final int QUEUE_MODE_UNAVAILABLE = -1;
    public static final int QUEUE_REPEAT_OFF = 0;
    public static final int QUEUE_REPEAT_ALL = 1;
    public static final int QUEUE_REPEAT_ONE = 2;
    private FinitePlaybackQueue mFiniteQueue;
    private PlaylistCatalogContinuation mCatalog;
    private Video mCatalogTrack;
    private Video mCatalogInternalNext;
    private CatalogPlaylistLoader.Result mPreparedCatalogTrack;
    private Disposable mCatalogLoad;
    private long mCatalogGeneration;
    private Video mDeferredCatalogEnd;
    private boolean mDeferredNaturalEnd;
    private FinitePlaylistLoader.Request mPlaylistRequest;
    private Disposable mPlaylistAction;
    private long mPlaylistRetryAfterMs;
    private final Playlist mPlaylist;
    private Video mPendingVideo;
    private SuggestionsController mSuggestionsController;
    private ErrorFixerController mErrorFixerController;
    private Disposable mFormatInfoAction;
    private final PlaybackMetadataRequest mFormatRequest = new PlaybackMetadataRequest("player");
    private Video mPoTokenReloadVideo;
    private long mPoTokenResumePositionMs;
    private final Runnable mReloadVideo = () -> {
        Video video = getVideo();
        if (video == mPoTokenReloadVideo && video != null && !video.isLive
                && video.pendingPosMs <= 0 && mPoTokenResumePositionMs > 0) {
            // Restore through VideoStateController, even if watch history isn't available.
            video.pendingPosMs = mPoTokenResumePositionMs;
        }
        mPoTokenReloadVideo = null;
        getMainController().onNewVideo(video);
    };
    private final Runnable mLoadNext = this::loadNext;
    private final Runnable mMetadataSync = () -> {
        if (getPlayer() != null) {
            waitMetadataSync(getVideo(), false);
        }
    };
    private final Runnable mRestartEngine = () -> {
        if (getPlayer() != null) {
            getPlayer().restartEngine(); // properly save position of the current track
        }
    };
    private final Runnable mOnApplyPlaybackMode = () -> {
        Video expected = mDeferredCatalogEnd;
        boolean natural = mDeferredNaturalEnd;
        mDeferredCatalogEnd = null;
        mDeferredNaturalEnd = false;
        if (getPlayer() != null && (expected == null || expected == getVideo())
                && getPlayer().getPositionMs() >= getPlayer().getDurationMs()) {
            applyPlaybackMode(getPlaybackMode(), natural);
        }
    };
    private final Runnable mShowProgressBar = () -> {
        if (getPlayer() != null) {
            getPlayer().showProgressBar(true);
        }
    };

    public VideoLoaderController() {
        mPlaylist = Playlist.instance();
    }

    @Override
    public void onInit() {
        mSuggestionsController = getController(SuggestionsController.class);
        mErrorFixerController = getController(ErrorFixerController.class);
    }

    @Override
    public void onNewVideo(Video item) {
        if (item == null) {
            return;
        }

        mFormatRequest.invalidate();
        cancelCatalogLoad();
        PlaylistCatalogContinuation catalog = item.takeCatalogContinuation();
        CatalogPlaylistLoader.Result prepared = mPreparedCatalogTrack;
        mPreparedCatalogTrack = null;
        if (catalog != null) mCatalog = catalog;
        else if (item != mCatalogTrack && item != mCatalogInternalNext) mCatalog = null;
        mCatalogTrack = mCatalog != null ? item : null;
        mCatalogInternalNext = null;
        LocalPlaybackQueue local = item.takeLocalQueueStart();
        if (local != null && local.positionOf(item) >= 0) {
            clearFiniteQueue();
            mFiniteQueue = new FinitePlaybackQueue(local);
            if (local.shouldShuffleOnStart() && mFiniteQueue.canShuffle()) {
                getPlayerData().setQueueShuffleEnabled(true);
                mFiniteQueue.startShuffle(item, new Random());
            }
        } else {
            selectPlaylist(item);
            if (prepared != null && prepared.first == item && prepared.verifiedRemote != null) {
                mFiniteQueue = prepared.verifiedRemote;
                if (isFiniteShuffleEnabled()) mFiniteQueue.startShuffle(item, new Random());
            }
        }
        item.isShuffled = false;

        if (!ownsLocalQueue(item) && !item.fromQueue && !item.belongsToPlaybackQueue()) {
            mPlaylist.add(item);
        } else {
            item.fromQueue = false;
        }

        if (getPlayer() != null && getPlayer().isEngineInitialized()) { // player is initialized
            // Fix improperly resized video after exit from PIP (Device Formuler Z8 Pro)
            loadVideo(item); // force play immediately even the same video
        } else {
            mPendingVideo = item;
        }
    }

    @Override
    public void onEngineInitialized() {
        if (getPlayer() == null) {
            return;
        }
        
        loadVideo(Helpers.firstNonNull(mPendingVideo, getVideo()));
        getPlayer().setButtonState(R.id.action_repeat, ownsLocalQueue(getVideo())
                ? getPlaybackMode() : getPlayerData().getPlaybackMode());
        mPendingVideo = null;
    }

    @Override
    public void onEngineReleased() {
        cancelCatalogLoad();
        disposeActions();
    }

    @Override
    public void onVideoLoaded(Video video) {
        if (getPlayer() == null) {
            return;
        }
        
        if (ownsLocalQueue(video)) {
            publishQueueMode();
            return;
        }
        getPlayer().setButtonState(R.id.action_repeat, video.finishOnEnded ? PlayerConstants.PLAYBACK_MODE_CLOSE : getPlayerData().getPlaybackMode());
        // Can't set title at this point
        //checkSleepTimer();
    }

    @Override
    public boolean onPreviousClicked() {
        loadPrevious();

        return true;
    }

    @Override
    public boolean onNextClicked() {
        if (getGeneralData().isChildModeEnabled()) {
            onPlayEnd();
        } else {
            loadNext();
        }

        return true;
    }

    public void loadPrevious() {
        cancelCatalogLoad();
        if (getPlayer() == null) {
            return;
        }

        int mode = getPlaybackMode();
        if (hasFiniteOrder(mode)) {
            openFiniteVideo(mFiniteQueue.adjacent(getVideo(), true, isFiniteShuffleActive(),
                    mode == PlayerConstants.PLAYBACK_MODE_ALL));
        } else if (mCatalog == null && !requiresVerifiedShuffle(mode)) {
            openVideoInt(mSuggestionsController.getPrevious());
        }

        if (getPlayerTweaksData().isPlayerUiOnNextEnabled()) {
            getPlayer().showOverlay(true);
        }
    }

    public void loadNext() {
        cancelCatalogLoad();
        if (getPlayer() == null || getVideo() == null) {
            return;
        }

        int mode = getPlaybackMode();
        if (hasFiniteOrder(mode)) {
            openFiniteVideo(getFiniteNext());
        } else if (mCatalog == null && !requiresVerifiedShuffle(mode)) {
            Video next = mSuggestionsController.getNext();
            if (next != null) {
                openVideoInt(next);
            } else {
                waitMetadataSync(getVideo(), true);
            }
        }

        if (getPlayerTweaksData().isPlayerUiOnNextEnabled()) {
            getPlayer().showOverlay(true);
        }
    }

    @Override
    public void onPlayEnd() {
        finishTrack(false);
    }

    @Override
    public void onNaturalPlayEnd() {
        finishTrack(true);
    }

    private void finishTrack(boolean natural) {
        if (getPlayer() == null) return;

        int playbackMode = getPlaybackMode();
        if (getAppDialogPresenter().isDialogShown() && !getAppDialogPresenter().isOverlay()
                && playbackMode != PlayerConstants.PLAYBACK_MODE_ONE) {
            mDeferredCatalogEnd = mCatalog == null ? null : getVideo();
            mDeferredNaturalEnd = natural;
            getAppDialogPresenter().setOnFinish(mOnApplyPlaybackMode);
        } else {
            applyPlaybackMode(playbackMode, natural);
        }
    }

    @Override
    public void onPlay() {
        cancelCatalogLoad();
    }

    @Override
    public void onPauseClicked() {
        cancelCatalogLoad();
    }

    @Override
    public void onBuffering() {
        cancelPendingCatalogLoad();
    }

    @Override
    public void onEngineError(int type, int rendererIndex, Throwable error) {
        cancelPendingCatalogLoad();
    }

    private void cancelPendingCatalogLoad() {
        if (RxHelper.isAnyActionRunning(mCatalogLoad)) cancelCatalogLoad();
    }

    @Override
    public void onSuggestionItemClicked(Video item) {
        openVideoInt(item);

        if (getPlayer() != null)
            getPlayer().showControls(false);
    }

    @Override
    public boolean onKeyDown(int keyCode) {
        Utils.removeCallbacks(mRestartEngine);

        return false;
    }

    /**
     * Force load and play!
     */
    private void loadVideo(Video item) {
        if (getPlayer() != null && item != null) {
            item.setPlaybackError(null);
            if (ownsLocalQueue(item)) {
                if (!getPlayer().isSuggestionsEmpty()) getPlayer().clearSuggestions();
            } else {
                mPlaylist.setCurrent(item);
                item.explicitlyQueued = false;
            }
            getPlayer().setVideo(item);
            getPlayer().resetPlayerState();
            loadFormatInfo(item);
        }
    }

    /**
     * Force load suggestions.
     */
    private void loadSuggestions(Video item) {
        if (getPlayer() == null) {
            return;
        }

        if (item != null) {
            if (!ownsLocalQueue(item)) mPlaylist.setCurrent(item);
            getPlayer().setVideo(item);
            mSuggestionsController.loadSuggestions(item);
        }
    }

    private void waitMetadataSync(Video current, boolean showLoadingMsg) {
        if (current == null || ownsLocalQueue(current)) {
            return;
        }

        if (current.nextMediaItem != null) {
            openVideoInt(Video.from(current.nextMediaItem));
        } else if (!current.isSynced) { // Maybe there's nothing left. E.g. when casting from phone
            // Wait in a loop while suggestions have been loaded...
            if (showLoadingMsg) {
                MessageHelpers.showMessage(getContext(), R.string.wait_data_loading);
            }
            // Short videos next fix (suggestions aren't loaded yet)
            boolean isEnded = getPlayer() != null && Math.abs(getPlayer().getDurationMs() - getPlayer().getPositionMs()) < 100;
            if (isEnded) {
                Utils.postDelayed(mMetadataSync, 1_000);
            }
        }
    }

    private void loadFormatInfo(Video video) {
        if (getPlayer() == null) {
            return;
        }

        // Fix no progress on next video (the engine may still buffering a bit)
        //getPlayer().showProgressBar(true);
        Utils.post(mShowProgressBar);
        disposeActions();

        ServiceManager service = YouTubeServiceManager.instance();
        service.allowRestrictedVideos(!getGeneralData().isChildModeEnabled());
        MediaItemService mediaItemManager = service.getMediaItemService();
        long request = mFormatRequest.start();
        mFormatInfoAction = mediaItemManager.getFormatInfoObserve(video.videoId)
                .subscribe(formatInfo -> {
                               if (mFormatRequest.accepts(request, video, getVideo())) {
                                   processFormatInfo(formatInfo, video, request);
                               }
                           },
                           error -> {
                               if (getPlayer() != null && mFormatRequest.accepts(request, video, getVideo())) {
                                   getPlayer().showProgressBar(false);
                                   mErrorFixerController.runFormatErrorAction(error);
                               }
                           });
    }

    private void processFormatInfo(MediaItemFormatInfo formatInfo, Video video, long request) {
        PlaybackView player = getPlayer();

        if (player == null) {
            return;
        }

        String bgImageUrl = null;

        video.sync(formatInfo);
        String reason = formatInfo.getPlayabilityReason();
        mFormatRequest.log(request, "appliedFormat titleUnchanged=true reasonPresent=" + (reason != null)
                + " reasonIsOk=" + "OK".equals(reason));

        // Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
        applyAspectRatio(formatInfo);

        if (formatInfo.getPaidContentText() != null && getSponsorBlockData().isPaidContentNotificationEnabled()) {
            MessageHelpers.showMessage(getContext(), formatInfo.getPaidContentText());
        }

        if (formatInfo.isUnplayable()) {
            if (isEmbedPlayer()) {
                player.finish();
                return;
            }

            showPlaybackError(player, video, reason, request);
            player.showProgressBar(false);
            mSuggestionsController.loadSuggestions(getVideo());
            bgImageUrl = getVideo().getBackgroundUrl();

            // 18+ video or the video is hidden/removed
            player.showOverlay(true);
            loadNextVideo(5_000);
        } else if (acceptAdaptiveFormats(formatInfo) && formatInfo.containsDashFormats() && !preferSabrLive(formatInfo)) {
            Log.d(TAG, "Loading regular video in dash format...");

            if (getPlayerTweaksData().isHighBitrateFormatsEnabled() && formatInfo.hasExtendedHlsFormats()) {
                player.openMerged(formatInfo, formatInfo.getHlsManifestUrl());
            } else {
                player.openDash(formatInfo);
            }
        } else if (acceptAdaptiveFormats(formatInfo) && formatInfo.containsSabrFormats()) {
            Log.d(TAG, "Loading video in sabr format...");
            player.openSabr(formatInfo);
        } else if (acceptDashLive(formatInfo)) {
            Log.d(TAG, "Loading live video (current or past live stream) in dash format...");
            player.openDashUrl(formatInfo.getDashManifestUrl());
        } else if (formatInfo.isLive() && formatInfo.containsHlsUrl()) {
            Log.d(TAG, "Loading live video (current or past live stream) in hls format...");
            player.openHlsUrl(formatInfo.getHlsManifestUrl());
        } else if (formatInfo.containsUrlFormats()) {
            Log.d(TAG, "Loading url list video. This is always LQ...");
            player.openUrlList(formatInfo.createUrlList());
        } else {
            Log.d(TAG, "Empty format info received. Seems future live translation. No video data to pass to the player.");
            showPlaybackError(player, video, reason, request);
            player.showProgressBar(false);
            mSuggestionsController.loadSuggestions(getVideo());
            bgImageUrl = getVideo().getBackgroundUrl();
            player.showOverlay(true);
            reloadVideo(30 * 1_000);
        }

        player.showBackground(bgImageUrl); // remove bg (if video playing) or set another bg
    }

    private void showPlaybackError(PlaybackView player, Video video, String reason, long request) {
        video.setPlaybackError(reason);
        player.setTitle(video.getPlaybackTitle());
        mFormatRequest.log(request, "updatedPlayerTitle usingReason=" + (reason != null));
    }

    private void reloadVideo(int delayMs) {
        if (getPlayer() == null) {
            return;
        }

        if (getPlayer().isEngineInitialized()) {
            Log.d(TAG, "Reloading the video...");
            Utils.postDelayed(mReloadVideo, delayMs);
        }
    }

    private void loadNextVideo(int delayMs) {
        if (getPlayer() == null) {
            return;
        }

        if (getPlayer().isEngineInitialized()) {
            Log.d(TAG, "Starting the next video...");
            Utils.postDelayed(mLoadNext, delayMs);
        }
    }

    private void restartEngine(int delayMs) {
        if (getPlayer() != null) {
            Log.d(TAG, "Restarting the engine...");
            Utils.postDelayed(mRestartEngine, delayMs);
        }
    }

    private void openVideoInt(Video item) {
        if (item == null) {
            return;
        }

        disposeActions();

        if (item.hasVideo()) {
            // NOTE: Next clicked: instant playback even a mix
            // NOTE: Bypass PIP fullscreen on next caused by startView
            getMainController().onNewVideo(item);
            //getPlayer().showOverlay(true);
        } else {
            VideoActionPresenter.instance(getContext()).apply(item);
        }
    }

    private boolean isActionsRunning() {
        return RxHelper.isAnyActionRunning(mFormatInfoAction);
    }

    private void disposeActions() {
        MediaServiceManager.instance().disposeActions();
        mFormatRequest.invalidate();
        RxHelper.disposeActions(mFormatInfoAction);
        Utils.removeCallbacks(mReloadVideo, mLoadNext, mRestartEngine, mMetadataSync);
        mPoTokenReloadVideo = null;
    }

    public void restartEngine() {
        restartEngine(1_000);
    }

    public void reloadVideo() {
        reloadVideo(1_000);
    }

    void reloadAfterPoTokenError(Video video, long resumePositionMs) {
        Utils.removeCallbacks(mReloadVideo, mRestartEngine);
        mPoTokenReloadVideo = video;
        mPoTokenResumePositionMs = resumePositionMs;
        reloadVideo();
    }

    private void applyPlaybackMode(int playbackMode, boolean natural) {
        if (getPlayer() == null) {
            return;
        }

        Video video = getVideo();
        // Fix simultaneous videos loading (e.g. when playback ends and user opens new video)
        if (video == null || isActionsRunning()) {
            return;
        }

        if (isEmbedPlayer()) {
            playbackMode = PlayerConstants.PLAYBACK_MODE_CLOSE;
        }

        if (playbackMode != PlayerConstants.PLAYBACK_MODE_ONE && hasFiniteOrder(playbackMode)) {
            Video next = getFiniteNext();
            if (next != null) {
                openFiniteVideo(next);
            } else if (!advanceCatalogAfterEnd(video, playbackMode, natural)) {
                stopPlayback();
            }
            return;
        }

        if ((mCatalog != null || requiresVerifiedShuffle(playbackMode)) && playbackMode != PlayerConstants.PLAYBACK_MODE_ONE) {
            stopPlayback();
            return;
        }

        switch (playbackMode) {
            case PlayerConstants.PLAYBACK_MODE_REVERSE_LIST:
                if (video.hasPlaylist() || video.belongsToChannelUploads() || video.belongsToChannel()) {
                    VideoGroup group = video.getGroup();
                    if (group != null && group.indexOf(video) != 0) { // stop after first
                        onPreviousClicked();
                    }
                    break;
                }
            case PlayerConstants.PLAYBACK_MODE_ALL:
                loadNext();
                break;
            case PlayerConstants.PLAYBACK_MODE_ONE:
                if (VERSION.SDK_INT <= 19) {
                    // Fix frozen image on Android 4
                    restartEngine();
                } else {
                    getPlayer().setPositionMs(0);
                }
                break;
            case PlayerConstants.PLAYBACK_MODE_CLOSE:
                // Close player if suggestions not shown
                // Except when playing from queue
                if (mPlaylist.getNext() != null && !getPlayerTweaksData().isQueueRespectsPlaybackMode()) {
                    loadNext();
                } else {
                    AppDialogPresenter dialog = getAppDialogPresenter();
                    if (!getPlayer().isSuggestionsShown() && (!dialog.isDialogShown() || dialog.isOverlay())) {
                        dialog.closeDialog();
                        getPlayer().finishReally();
                    }
                }
                break;
            case PlayerConstants.PLAYBACK_MODE_PAUSE:
                // Stop player after each video.
                // Except when playing from queue
                if (mPlaylist.getNext() != null && !getPlayerTweaksData().isQueueRespectsPlaybackMode()) {
                    loadNext();
                } else {
                    stopPlayback();
                }
                break;
            case PlayerConstants.PLAYBACK_MODE_LIST:
                // if video has a playlist load next or restart playlist
                if (video.hasNextPlaylist() || mPlaylist.getNext() != null) {
                    loadNext();
                } else {
                    //restartPlaylistIfNeeded();
                    stopPlayback();
                }
                break;
            default:
                Log.e(TAG, "Undetected repeat mode " + playbackMode);
                break;
        }
    }

    public io.reactivex.disposables.Disposable playAccountCatalog(PlaylistCatalogContinuation plan,
            io.reactivex.functions.BooleanSupplier isCurrent, PlaybackPresenter presenter) {
        ServiceManager service = YouTubeServiceManager.instance();
        return CatalogPlaylistLoader.start(getContext(), service, plan).subscribe(result -> {
            if (!isCurrent.getAsBoolean() || !plan.acceptsAccount(CatalogPlaylistLoader.accountId(service))) return;
            if (result.first == null) {
                MessageHelpers.showMessage(getContext(), R.string.edify_account_playlists_error);
                return;
            }
            mPreparedCatalogTrack = result;
            presenter.openVideo(result.first);
        }, error -> {
            if (isCurrent.getAsBoolean()) MessageHelpers.showMessage(getContext(), R.string.edify_account_playlists_error);
        });
    }

    private boolean advanceCatalogAfterEnd(Video ended, int mode, boolean natural) {
        PlaybackView owner = getPlayer();
        PlaylistCatalogContinuation plan = mCatalog;
        if (!mayAdvanceCatalog(natural, mode, hasFinitePlaylist(), plan != null)
                || plan.next() == null || !owner.getPlayWhenReady()) return false;
        if (RxHelper.isAnyActionRunning(mCatalogLoad)) return true;
        ServiceManager service = YouTubeServiceManager.instance();
        if (!plan.current().isLocal() && (!plan.acceptsAccount(CatalogPlaylistLoader.accountId(service))
                || plan.current().remoteId == null || !plan.current().remoteId.equals(finitePlaylistId(ended)))) return false;

        long generation = ++mCatalogGeneration;
        mCatalogLoad = CatalogPlaylistLoader.next(getContext(), service, plan).subscribe(result -> {
            if (!catalogLoadIsCurrent(generation, owner, ended)) return;
            if (repeatModeChangedDuringCatalogLoad()) return;
            if (result.first == null) {
                stopPlayback();
                return;
            }
            PlaylistCatalogContinuation next = result.first.getCatalogContinuation();
            if (next != null && !next.current().isLocal() && !next.acceptsAccount(CatalogPlaylistLoader.accountId(service))) {
                stopPlayback();
                return;
            }
            mPreparedCatalogTrack = result;
            openVideoInt(result.first);
        }, error -> {
            if (catalogLoadIsCurrent(generation, owner, ended) && !repeatModeChangedDuringCatalogLoad()) stopPlayback();
        }, () -> {
            if (catalogLoadIsCurrent(generation, owner, ended) && !repeatModeChangedDuringCatalogLoad()) stopPlayback();
        });
        return true;
    }

    private boolean repeatModeChangedDuringCatalogLoad() {
        int mode = getPlaybackMode();
        if (mode != PlayerConstants.PLAYBACK_MODE_ALL && mode != PlayerConstants.PLAYBACK_MODE_ONE) return false;
        applyPlaybackMode(mode, false);
        return true;
    }

    static boolean mayAdvanceCatalog(boolean natural, int mode, boolean verifiedQueue, boolean hasCatalog) {
        return natural && verifiedQueue && hasCatalog
                && (mode == PlayerConstants.PLAYBACK_MODE_LIST || mode == PlayerConstants.PLAYBACK_MODE_SHUFFLE);
    }

    private boolean catalogLoadIsCurrent(long generation, PlaybackView owner, Video ended) {
        return acceptsCatalogCallback(generation, mCatalogGeneration, owner, getPlayer(),
                ended, getVideo(), owner.getPlayWhenReady(), owner.isPlaying());
    }

    static boolean acceptsCatalogCallback(long request, long current, Object owner, Object activeOwner,
                                          Video ended, Video currentVideo, boolean playWhenReady, boolean playing) {
        return request == current && owner == activeOwner && ended == currentVideo && playWhenReady && !playing;
    }

    private void cancelCatalogLoad() {
        mCatalogGeneration++;
        RxHelper.disposeActions(mCatalogLoad);
        mCatalogLoad = null;
        mDeferredNaturalEnd = false;
    }

    private void stopPlayback() {
        if (getPlayer() == null) {
            return;
        }

        getPlayer().setPositionMs(getPlayer().getDurationMs());
        getPlayer().setPlayWhenReady(false);
        if (!ownsLocalQueue(getVideo())) getPlayer().showSuggestions(true);
    }

    private void restartPlaylistIfNeeded() {
        if (getPlayer() == null || getVideo() == null) {
            return;
        }
        
        VideoGroup group = getVideo().getGroup(); // Get the VideoGroup (playlist)

        if (group != null && !group.isEmpty() && getVideo().belongsToSamePlaylistGroup()) {
            openVideoInt(group.get(0));
        } else {
            Log.e(TAG, "VideoGroup is null or empty. Can't restart playlist.");
            stopPlayback();
        }
    }

    private boolean acceptAdaptiveFormats(MediaItemFormatInfo formatInfo) {
        if (getPlayerData().isLegacyCodecsForced() && formatInfo.containsUrlFormats()) {
            return false;
        }

        if (getPlayerTweaksData().isHlsStreamsForced() && formatInfo.isLive() && formatInfo.containsHlsUrl()) {
            return false;
        }

        if (formatInfo.isLive() && getPlayerTweaksData().isDashUrlStreamsForced() && formatInfo.containsDashUrl()) {
            return false;
        }

        if (formatInfo.isLive() && getPlayerTweaksData().isHlsStreamsForced() && formatInfo.containsHlsUrl()) {
            return false;
        }

        return true;
    }

    private boolean preferSabrLive(MediaItemFormatInfo formatInfo) {
        return getMediaServiceData().isSabrLiveEnabled() && formatInfo.isLive() && formatInfo.containsSabrFormats();
    }

    private boolean acceptDashLive(MediaItemFormatInfo formatInfo) {
        if (getPlayerTweaksData().isHlsStreamsForced() && formatInfo.isLive() && formatInfo.containsHlsUrl()) {
            return false;
        }

        return formatInfo.isLive() && formatInfo.containsDashUrl();
    }

    @Override
    public void onMetadata(MediaItemMetadata metadata) {
        Video video = getVideo();
        if (video == null || getPlayer() == null || metadata == null) return;

        selectPlaylist(video);
        if (mFiniteQueue != null && !mFiniteQueue.containsCurrent(video, metadata.getPlaylistInfo())) {
            mFiniteQueue = null;
            mPlaylistRetryAfterMs = 0;
        }
        publishQueueMode();
        if (mPlaylistRequest == null || mFiniteQueue != null || RxHelper.isAnyActionRunning(mPlaylistAction)
                || SystemClock.elapsedRealtime() < mPlaylistRetryAfterMs) return;

        String playlistId = finitePlaylistId(video);
        String playlistParams = video.playlistParams;
        FinitePlaylistLoader.Request request = mPlaylistRequest;
        ServiceManager service = YouTubeServiceManager.instance();
        mPlaylistRetryAfterMs = SystemClock.elapsedRealtime() + PLAYLIST_RETRY_DELAY_MS;
        mPlaylistAction = RxHelper.<FinitePlaybackQueue>create(emitter -> {
            FinitePlaybackQueue queue = FinitePlaylistLoader.load(playlistId, metadata, new FinitePlaylistLoader.Source() {
                @Override
                public MediaItemMetadata fromStart() {
                    return service.getMediaItemService().getMetadata(null, playlistId, 0, playlistParams);
                }

                @Override
                public MediaGroup nextPage(MediaGroup page) {
                    return service.getContentService().continuePlaylistGroup(page);
                }
            }, emitter::isDisposed, message -> Log.i(PLAYLIST_TAG, message));
            if (queue != null && !emitter.isDisposed()) emitter.onNext(queue);
            if (!emitter.isDisposed()) emitter.onComplete();
        }).subscribe(queue -> {
            Video current = getVideo();
            if (getPlayer() == null || !request.isCurrent(mPlaylistRequest, finitePlaylistId(current))) return;
            if (queue.indexOf(current) < 0) {
                Log.i(PLAYLIST_TAG, "eligibility=rejected reason=current_entry_unresolved");
                return;
            }
            mFiniteQueue = queue;
            publishQueueMode();
        }, error -> Log.i(PLAYLIST_TAG, "eligibility=rejected reason=metadata_request_failed"));
    }

    private static String finitePlaylistId(Video video) {
        if (video == null || video.isRemote) return null;
        String id = video.getPlaylistId();
        return id == null || id.isEmpty() || id.startsWith("RD") ? null : id;
    }

    private void selectPlaylist(Video video) {
        if (ownsLocalQueue(video)) return;
        if (mFiniteQueue != null && mFiniteQueue.isLocal()) clearFiniteQueue();
        String id = finitePlaylistId(video);
        if (mPlaylistRequest == null ? id == null : mPlaylistRequest.matches(id)) return;
        clearFiniteQueue();
        mPlaylistRequest = id == null ? null : new FinitePlaylistLoader.Request(id);
    }

    private void clearFiniteQueue() {
        RxHelper.disposeActions(mPlaylistAction);
        mPlaylistAction = null;
        mPlaylistRetryAfterMs = 0;
        mPlaylistRequest = null;
        mFiniteQueue = null;
    }

    @Override
    public void onFinish() {
        cancelCatalogLoad();
        mCatalog = null;
        mCatalogTrack = null;
        mCatalogInternalNext = null;
        mPreparedCatalogTrack = null;
        mDeferredCatalogEnd = null;
        disposeActions();
        Utils.removeCallbacks(mShowProgressBar);
        getAppDialogPresenter().removeOnFinish(mOnApplyPlaybackMode);
        mPendingVideo = null;
        clearFiniteQueue();
    }

    public int getSessionRepeatMode() {
        if (!canSetQueueModes()) return QUEUE_MODE_UNAVAILABLE;
        return sessionRepeatMode(getPlaybackMode(), hasFinitePlaylist());
    }

    public int getSessionShuffleMode() {
        if (!canSetQueueModes() || !hasFinitePlaylist() || !mFiniteQueue.canShuffle()) return QUEUE_MODE_UNAVAILABLE;
        return hasFiniteOrder(getPlaybackMode()) && isFiniteShuffleActive() ? 1 : 0;
    }

    public void cycleSessionRepeat() {
        if (!canSetQueueModes()) return;
        getPlayerData().setQueueRepeatPlaybackMode(nextSessionPlaybackMode(getPlaybackMode(), hasFinitePlaylist()));
        publishQueueMode();
    }

    void setLocalRepeatPlaybackMode(int mode) {
        if (!ownsLocalQueue(getVideo()) || !canSetQueueModes()) return;
        getPlayerData().setQueueRepeatPlaybackMode(localPlaybackMode(mode));
        publishQueueMode();
    }

    public void toggleSessionShuffle() {
        int shuffle = getSessionShuffleMode();
        if (shuffle == QUEUE_MODE_UNAVAILABLE) return;
        if (!hasFiniteOrder(getPlaybackMode())) getPlayerData().setPlaybackMode(PlayerConstants.PLAYBACK_MODE_LIST);
        getPlayerData().setQueueShuffleEnabled(shuffle == 0);
        if (shuffle == 0) {
            mFiniteQueue.startShuffle(getVideo(), new Random());
        } else {
            mFiniteQueue.clearShuffle();
        }
        publishQueueMode();
    }

    static int sessionRepeatMode(int playbackMode, boolean finite) {
        if (playbackMode == PlayerConstants.PLAYBACK_MODE_ONE) return QUEUE_REPEAT_ONE;
        if (finite && playbackMode == PlayerConstants.PLAYBACK_MODE_ALL) return QUEUE_REPEAT_ALL;
        return QUEUE_REPEAT_OFF;
    }

    static int nextSessionPlaybackMode(int playbackMode, boolean finite) {
        switch (sessionRepeatMode(playbackMode, finite)) {
            case QUEUE_REPEAT_ONE:
                return finite ? PlayerConstants.PLAYBACK_MODE_LIST : PlayerConstants.PLAYBACK_MODE_ALL;
            case QUEUE_REPEAT_ALL:
                return PlayerConstants.PLAYBACK_MODE_ONE;
            default:
                return finite ? PlayerConstants.PLAYBACK_MODE_ALL : PlayerConstants.PLAYBACK_MODE_ONE;
        }
    }

    private boolean canSetQueueModes() {
        Video video = getVideo();
        return getPlayer() != null && video != null && video.hasVideo() && !video.isLive
                && !video.isUpcoming && !video.isUnplayable && !video.finishOnEnded && !isEmbedPlayer()
                && !getGeneralData().isChildModeEnabled()
                && !(video.belongsToShortsGroup() && getPlayerTweaksData().isLoopShortsEnabled());
    }

    boolean ownsLocalQueue(Video video) {
        return mFiniteQueue != null && mFiniteQueue.isLocal() && mFiniteQueue.indexOf(video) >= 0;
    }

    private boolean hasFinitePlaylist() {
        return mFiniteQueue != null && mFiniteQueue.indexOf(getVideo()) >= 0;
    }

    private boolean hasFiniteOrder(int mode) {
        return (mode == PlayerConstants.PLAYBACK_MODE_LIST || mode == PlayerConstants.PLAYBACK_MODE_ALL
                || mode == PlayerConstants.PLAYBACK_MODE_ONE || mode == PlayerConstants.PLAYBACK_MODE_SHUFFLE)
                && hasFinitePlaylist();
    }

    private boolean requiresVerifiedShuffle(int mode) {
        return mode == PlayerConstants.PLAYBACK_MODE_SHUFFLE
                || (mPlaylistRequest != null && !hasFinitePlaylist()
                    && (mode == PlayerConstants.PLAYBACK_MODE_ALL || mode == PlayerConstants.PLAYBACK_MODE_LIST
                        || mode == PlayerConstants.PLAYBACK_MODE_ONE)
                    && getPlayerData().isQueueShuffleEnabled());
    }

    private boolean isFiniteShuffleActive() {
        return hasFinitePlaylist() && isFiniteShuffleEnabled();
    }

    private boolean isFiniteShuffleEnabled() {
        return mFiniteQueue.canShuffle() && getPlayerData().isQueueShuffleEnabled();
    }

    public Video peekContextNext() {
        if (getPlayer() == null || getVideo() == null) return null;
        int mode = getPlaybackMode();
        if (mode == PlayerConstants.PLAYBACK_MODE_ONE) return null;
        if (hasFiniteOrder(mode)) {
            Video next = getFiniteNext(false);
            return next != null && (next.explicitlyQueued || mFiniteQueue.indexOf(next) >= 0) ? next : null;
        }
        if (mCatalog != null || requiresVerifiedShuffle(mode)) return null;
        if (mode != PlayerConstants.PLAYBACK_MODE_ALL && mode != PlayerConstants.PLAYBACK_MODE_LIST
                && (getPlayerTweaksData().isQueueRespectsPlaybackMode()
                || mode != PlayerConstants.PLAYBACK_MODE_CLOSE && mode != PlayerConstants.PLAYBACK_MODE_PAUSE)) return null;
        Video next = mPlaylist.getNext();
        return next != null && next.explicitlyQueued ? next : null;
    }

    public boolean canNavigatePrevious() {
        int mode = getPlaybackMode();
        if (getPlayer() == null || getVideo() == null) return false;
        return !hasFiniteOrder(mode) || mFiniteQueue.adjacent(getVideo(), true, isFiniteShuffleActive(),
                mode == PlayerConstants.PLAYBACK_MODE_ALL) != null;
    }

    public boolean canNavigateNext() {
        if (getPlayer() == null || getVideo() == null) return false;
        int mode = getPlaybackMode();
        if (hasFiniteOrder(mode)) return getFiniteNext(false) != null;
        return mCatalog == null && !requiresVerifiedShuffle(mode);
    }

    private static boolean isQueueCandidate(Video video) {
        return video != null && (video.fromQueue || video.belongsToPlaybackQueue());
    }

    private Video getFiniteNext() {
        return getFiniteNext(true);
    }

    private Video getFiniteNext(boolean markQueued) {
        if (mCatalog == null && !mFiniteQueue.isLocal() && !isFiniteShuffleActive()) {
            Video queued = mPlaylist.getNext();
            if (isQueueCandidate(queued)) {
                if (markQueued) queued.fromQueue = true;
                return queued;
            }
        }
        return mFiniteQueue.adjacent(getVideo(), false, isFiniteShuffleActive(),
                getPlaybackMode() == PlayerConstants.PLAYBACK_MODE_ALL);
    }

    private void openFiniteVideo(Video next) {
        if (next != null && !mFiniteQueue.isLocal() && isFiniteShuffleActive()) {
            // Advance within the playlist while keeping explicit requests after the current item.
            mPlaylist.next(next);
            next.fromQueue = true;
        }
        if (next != null && mCatalog != null && mFiniteQueue.indexOf(next) >= 0) mCatalogInternalNext = next;
        openVideoInt(next);
    }

    private void publishQueueMode() {
        getPlayer().setButtonState(R.id.action_repeat, getPlaybackMode());
        int mode = getPlaybackMode();
        getPlayer().setNextTitle(hasFiniteOrder(mode) ? getFiniteNext()
                : requiresVerifiedShuffle(mode) ? null : mSuggestionsController.getNext());
    }

    private int getPlaybackMode() {
        int playbackMode = getPlayerData().getPlaybackMode();

        Video video = getVideo();
        if (video != null && video.finishOnEnded) {
            playbackMode = PlayerConstants.PLAYBACK_MODE_CLOSE;
        } else if (video != null && video.belongsToShortsGroup() && getPlayerTweaksData().isLoopShortsEnabled()) {
            playbackMode = PlayerConstants.PLAYBACK_MODE_ONE;
        }
        return ownsLocalQueue(video) && !video.finishOnEnded ? localPlaybackMode(playbackMode) : playbackMode;
    }

    static int localPlaybackMode(int mode) {
        return mode == PlayerConstants.PLAYBACK_MODE_ALL || mode == PlayerConstants.PLAYBACK_MODE_ONE
                ? mode : PlayerConstants.PLAYBACK_MODE_LIST;
    }

    /**
     * Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
     */
    private void applyAspectRatio(MediaItemFormatInfo formatInfo) {
        if (getPlayer() == null) {
            return;
        }

        // Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
        if (formatInfo.containsDashFormats()) {
            MediaFormat format = formatInfo.getAdaptiveFormats().get(0);
            int width = format.getWidth();
            int height = format.getHeight();
            boolean isShorts = width < height;
            if (width > 0 && height > 0 && (getPlayerData().getAspectRatio() == PlayerData.ASPECT_RATIO_DEFAULT || isShorts)) {
                getPlayer().setAspectRatio((float) width / height);
            } else {
                getPlayer().setAspectRatio(getPlayerData().getAspectRatio());
            }
        }
    }

    private void preloadNextVideoIfNeeded() {
        if (isEmbedPlayer() || getPlayer() == null || getVideo() == null || getVideo().isLive) {
            return;
        }

        if (getPlayer().getDurationMs() - getPlayer().getPositionMs() < 50_000) {
            MediaServiceManager.instance().loadFormatInfo(mSuggestionsController.getNext(), formatInfo -> {});
        }
    }
}
