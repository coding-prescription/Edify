package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.media.session.PlaybackState;
import android.os.Build.VERSION;
import android.os.Bundle;
import android.os.SystemClock;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.leanback.app.RowsSupportFragment;
import androidx.leanback.media.PlayerAdapter;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.ClassPresenterSelector;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.OnItemViewSelectedListener;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.RowPresenter.ViewHolder;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestManager;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.github.vkay94.dtpv.DoubleTapPlayerAdapter;
import com.github.vkay94.dtpv.DoubleTapPlayerView;
import com.github.vkay94.dtpv.youtube.YouTubeOverlay;
import com.github.vkay94.dtpv.youtube.YouTubeOverlay.PerformListener;
import com.google.android.exoplayer2.ControlDispatcher;
import com.google.android.exoplayer2.DefaultControlDispatcher;
import com.google.android.exoplayer2.DefaultRenderersFactory;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.util.EdifyAudioLog;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.ext.leanback.LeanbackPlayerAdapter;
import com.google.android.exoplayer2.ext.mediasession.MediaSessionConnector;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.trackselection.TrackSelectionArray;
import com.google.android.exoplayer2.trackselection.AdaptiveTrackSelection;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector;
import com.google.android.exoplayer2.util.Util;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.DebugInfoManager;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ExoPlayerInitializer;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.SubtitleManager;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.renderer.CustomOverridesRenderersFactory;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector;
import com.liskovsoft.smartyoutubetv2.common.misc.BackgroundPlaybackService;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.BuildConfig;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokDestination;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.SeekModePlaybackFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface.SurfacePlaybackFragmentGlueHost;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.BackboneQueueNavigator;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue.OnActionClickedListener;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar.StoryboardSeekDataProvider;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.LiveChatView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.DateTimeView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.EndingTimeView;
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Plays selected video, loads playlist and related videos, and delegates playback to
 * {@link VideoPlayerGlue}.
 */
public class PlaybackFragment extends SeekModePlaybackFragment implements PlaybackView {
    private static final String TAG = PlaybackFragment.class.getSimpleName();
    private static final String SELECTED_VIDEO_ID = "SelectedVideoId";
    private static final int UPDATE_DELAY_MS = 100;
    private static final int SUGGESTIONS_START_INDEX = 1;
    // Session protocol shared with CleanYourTV; these actions operate on Edify's queue.
    private static final String QUEUE_SHUFFLE_ACTION = "org.smarttube.queue.SHUFFLE";
    private static final String QUEUE_REPEAT_ACTION = "org.smarttube.queue.REPEAT";
    private static final String QUEUE_MODE = "mode";
    private static final String QUEUE_MEDIA_ID = "mediaId";
    private static final String QUEUE_PLAYLIST_ID = "playlistId";
    private static final int SESSION_ARTWORK_SIZE = 160;
    private static final Pattern YOUTUBE_VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private final PlaybackArtwork<Bitmap> mSessionArtwork = new PlaybackArtwork<>();
    private RequestManager mSessionArtworkLoader;
    private CustomTarget<Bitmap> mSessionArtworkTarget;
    private VideoPlayerGlue mPlayerGlue;
    private EdifyVinylPlayer mVinyl;
    private static final boolean FGS_EXPERIMENT = BuildConfig.DEBUG && "stbeta".equals(BuildConfig.FLAVOR);
    private SimpleExoPlayer mPlayer;
    private int mPlaybackServiceRequest;
    private final PlaybackServiceLifecycle mPlaybackServiceLifecycle = new PlaybackServiceLifecycle();
    private final PlaybackDismissal mPlaybackDismissal = new PlaybackDismissal();
    private final Runnable mPlaybackServiceTimeout = this::updatePlaybackService;
    // setVideo can precede the new source. Wait for its tracks before reading duration.
    private String mVinylTimelineId;

    boolean hasVinylTimeline(String id) {
        return id != null && id.equals(mVinylTimelineId) && mPlayer != null && !mPlayer.getCurrentTimeline().isEmpty();
    }

    private final Player.EventListener mVinylStateListener = new Player.EventListener() {
        @Override public void onTracksChanged(TrackGroupArray groups, TrackSelectionArray selections) {
            Video video = getVideo();
            mVinylTimelineId = groups.length == 0 || video == null ? null : video.videoId;
        }

        @Override public void onPositionDiscontinuity(int reason) {
            if (mVinyl != null) mVinyl.syncLyrics(true);
        }

        @Override public void onIsPlayingChanged(boolean isPlaying) {
            if (mVinyl != null) mVinyl.updatePlaybackAnimation();
            if (!FGS_EXPERIMENT && mPlaybackPresenter != null) mPlaybackPresenter.refreshBackgroundPlaybackState();
        }
    };
    private final Player.EventListener mPlaybackServiceListener = new Player.EventListener() {
        @Override
        public void onPlayerStateChanged(boolean playWhenReady, int playbackState) {
            updatePlaybackService();
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            updatePlaybackService();
            if (mPlaybackPresenter != null) mPlaybackPresenter.refreshBackgroundPlaybackState();
        }
    };
    private PlaybackPresenter mPlaybackPresenter;
    private ArrayObjectAdapter mRowsAdapter;
    private ListRowPresenter mRowPresenter;
    private VideoCardPresenter mCardPresenter;
    private ShortsCardPresenter mShortsPresenter;
    private Map<Integer, VideoGroupObjectAdapter> mVideoGroupAdapters;
    private ExoPlayerController mExoPlayerController;
    private ExoPlayerInitializer mPlayerInitializer;
    private SubtitleManager mSubtitleManager;
    private DebugInfoManager mDebugInfoManager;
    private UriBackgroundManager mBackgroundManager;
    private RowsSupportFragment mRowsSupportFragment;
    private boolean mIsUIAnimationsEnabled = false;
    private boolean mIsEngineBlocked;
    private MediaSessionCompat mMediaSession;
    private MediaSessionConnector mMediaSessionConnector;
    private DoubleTapPlayerAdapter mDoubleTapPlayerAdapter;
    private YouTubeOverlay mYouTubeOverlay;
    private Boolean mIsControlsShownPreviously;
    private Video mPendingFocus;
    private String mSelectedVideoId;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(null); // trying to fix bug with presets

        if (getContext() == null) {
            throw new IllegalStateException("Can't create PlaybackFragment: the context is null");
        }

        mSelectedVideoId = savedInstanceState != null ? savedInstanceState.getString(SELECTED_VIDEO_ID, null) : null;
        mVideoGroupAdapters = new HashMap<>();
        mBackgroundManager = getLeanbackActivity().getBackgroundManager();
        mBackgroundManager.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.player_background));
        mPlayerInitializer = new ExoPlayerInitializer(getContext());

        mPlaybackPresenter = PlaybackPresenter.instance(getContext());
        mPlaybackPresenter.setView(this);
        mExoPlayerController = new ExoPlayerController(getContext(), mPlaybackPresenter);

        // Fix open previous video
        if (mPlaybackPresenter.getVideo() != null) {
            mSelectedVideoId = null;
        }

        initPresenters();
        setupEventListeners();
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        mPlaybackPresenter.onViewInitialized();

        if (mSelectedVideoId != null) {
            mPlaybackPresenter.openVideo(mSelectedVideoId);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = super.onCreateView(inflater, container, savedInstanceState);

        // We should use internal progress manager because it's used in many places like Exo engine etc.
        // ProgressBar.setRootView already called at this moment.
        ProgressBarManager.setup(getProgressBarManager(), (ViewGroup) root);
        if (com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites.isEnabled(requireContext())) {
            ViewGroup stock = root.findViewById(R.id.playback_controls_dock);
            stock.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            stock.setFocusable(false);
            stock.setAlpha(0);
            stock.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            mVinyl = new EdifyVinylPlayer(this, mPlaybackPresenter);
            ((ViewGroup) root).addView(mVinyl, new android.widget.FrameLayout.LayoutParams(-1, -1));
        }

        return root;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Store position in case activity is crashed
        outState.putString(SELECTED_VIDEO_ID, getVideo() != null ? getVideo().videoId : null);
    }

    /**
     * Update background depending what's shown: controls or suggestions
     */
    private void updatePlayerBackground() {
        if (isOverlayShown()) {
            setBackgroundResource(isSuggestionsShown() ? R.drawable.player_background_suggestions : R.drawable.player_background_controls);
        }
    }

    // NOTE: depending of SDK version Start/Stop may be called with delay (SDK_INT > 23) or not called at all (PIP/Dialogs)!

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    @Override
    public void onStart() {
        super.onStart();

        // Fix controls pop-up on Activity start/resume.
        // Should be called on earlier stage.
        hideControlsOverlay(true);

        if (Util.SDK_INT > 23) {
            initializePlayer();
        }
    }

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    @Override
    public void onStop() {
        if (mVinyl != null) mVinyl.stopMotion();
        super.onStop();

        if (Util.SDK_INT > 23) {
            maybeReleasePlayer();
        }
        if (BackgroundPlaybackService.isRequested(mPlaybackServiceRequest)) {
            int request = mPlaybackServiceRequest;
            Utils.postDelayed(() -> BackgroundPlaybackService.logImportance("activityStopped", request), 750);
        }
    }

    @Override
    public void onResume() {
        super.onResume();

        if ((Util.SDK_INT <= 23 || mPlayer == null)) {
            initializePlayer();
        }

        // NOTE: don't move this into another place! Multiple components rely on it.
        mPlaybackPresenter.onViewResumed();

        showHideWidgets(true); // PIP mode fix
        blockEngine(false); // reset bg mode
        if (FGS_EXPERIMENT) {
            updatePlaybackService();
        }
        if (mVinyl != null) mVinyl.resume();
        //ExoPlayerInitializer.enableAudioFocus(mPlayer, true); // Restore focus after PIP
    }

    @Override
    public void onPause() {
        if (mVinyl != null) mVinyl.pause();
        super.onPause();

        // NOTE: don't move this into another place! Multiple components rely on it.
        mPlaybackPresenter.onViewPaused();

        if (Util.SDK_INT <= 23) {
            maybeReleasePlayer();
        }

        showHideWidgets(false); // PIP mode fix
        //ExoPlayerInitializer.enableAudioFocus(mPlayer, false); // Disable focus in PIP
    }

    public void onDispatchKeyEvent(KeyEvent event) {
        // NOP
    }

    public void onDispatchTouchEvent(MotionEvent event) {
        if (mVinyl != null) return;
        if (mDoubleTapPlayerAdapter != null && !isOverlayShown()) {
            boolean handled = mDoubleTapPlayerAdapter.onTouchEvent(event);

            if (handled)
                return;
        }

        applyTickle(event);
    }

    public void onDispatchGenericMotionEvent(MotionEvent event) {
        if (mVinyl != null) return;
        applyTickle(event);
    }

    private void applyTickle(MotionEvent event) {
        if (getView() != null && !isOverlayShown()) {
            getView().requestFocus(); // fix mouse DPAD emulation on API 28+
        }

        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            tickle(); // show Player UI
        }

        mPlaybackPresenter.onKeyDown(-1); // reset ui timer
    }

    public void onFinish() {
        if (mVinyl != null) mVinyl.clear();
        stopPlaybackService("finish");
        if (Util.SDK_INT > 23) {
            maybeReleasePlayer();
        }

        mPlaybackPresenter.onFinish();
    }

    public void onPIPChanged(boolean isInPIP) {
        if (!isInPIP) {
            // Fix partially disappeared buttons after exit from PIP???
            notifyPlaybackRowChanged();
        }
    }

    @Override
    protected void onSeekPositionChanged(long positionMs) {
        mPlaybackPresenter.onSeekPositionChanged(positionMs);
    }

    public void skipToNext() {
        if (mPlayerGlue != null) {
            mPlayerGlue.next();
        }
    }

    public void skipToPrevious() {
        if (mPlayerGlue != null) {
            mPlayerGlue.previous();
        }
    }

    public void rewind() {
        if (mPlayerGlue != null) {
            mPlayerGlue.rewind();
        }
    }

    public void fastForward() {
        if (mPlayerGlue != null) {
            mPlayerGlue.fastForward();
        }
    }

    private int getPlayerRowIndex() {
        int selectedPosition = 0;

        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            selectedPosition = mRowsSupportFragment.getVerticalGridView().getSelectedPosition();
        }

        return selectedPosition;
    }

    private void setPlayerRowIndex(int index) {
        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            mRowsSupportFragment.getVerticalGridView().setSelectedPosition(index);
        }
    }

    @Override
    public void restartEngine() {
        if (mPlaybackDismissal.isRequested()) return;
        if (isDetached() || getContext() == null) {
            Log.e(TAG, "Can't restart engine. Seems that player activity is being destroyed.");
            return;
        }

        beginPlaybackServiceHandoff();
        releasePlayer(true);
        // Improve memory usage??? Player may hangs on a second after close
        //Runtime.getRuntime().gc();
        initializePlayer();
    }

    @Override
    public void reloadPlayback() {
        if (mPlayer != null) {
            mPlaybackPresenter.onEngineReleased();
            mPlaybackPresenter.onEngineInitialized();
        }
    }

    /**
     * Internal method. Intended for enclosed Activity.
     */
    public void maybeReleasePlayer() {
        android.util.Log.i(EdifyAudioLog.TAG, "engineReleaseCheck retainEngine=" + isEngineBlocked()
                + " hasPlayer=" + (mPlayer != null));
        if (isEngineBlocked()) {
            Log.d(TAG, "releasePlayer: Playback activity is blocked. Exiting...");
            return;
        }

        releasePlayer();
    }

    private void releasePlayer() {
        releasePlayer(false);
    }

    private void releasePlayer(boolean replacingEngine) {
        if (!replacingEngine) {
            stopPlaybackService("engineReleased");
        }
        android.util.Log.i(EdifyAudioLog.TAG, "fragmentRelease retainEngine=" + isEngineBlocked()
                + " hasPlayer=" + (mPlayer != null));
        if (mPlayer != null) {
            Log.d(TAG, "releasePlayer: Start releasing player engine...");
            mPlaybackPresenter.onEngineReleased();
            destroyPlayerObjects();
        }
    }

    private void initializePlayer() {
        if (mPlaybackDismissal.isRequested()) return;
        if (mPlayer != null) {
            Log.d(TAG, "Skip player initialization.");
            return;
        }

        createPlayerObjects();

        mPlaybackPresenter.setView(this); // replaced by the embed player?
        mPlaybackPresenter.onEngineInitialized();
    }

    private void destroyPlayerObjects() {
        mSessionArtwork.select(null, null);
        clearArtworkTarget();
        mSessionArtworkLoader = null;
        mPlayer.removeListener(mVinylStateListener);
        if (FGS_EXPERIMENT) {
            mPlayer.removeListener(mPlaybackServiceListener);
        }
        setAdapter(null); // PlayerGlue->LeanbackPlayerAdapter->Context memory leak fix
        if (mRowsAdapter != null) {
            mRowsAdapter.clear();
            mRowsAdapter = null;
        }
        // pollution exo SegmentBase.SegmentTimelineElement 3 million allocation and grown after the player reinstantiation
        setPlaybackRow(null);
        setOnPlaybackItemViewClickedListener(null);
        setHostCallback(null);
        setPlaybackSeekUiClient(null);
        setPlaybackRowPresenter(null);
        setOnKeyInterceptListener(null);
        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            mRowsSupportFragment.getVerticalGridView().setAdapter(null);
            mRowsSupportFragment.getBridgeAdapter().clear();
            mRowsSupportFragment.getBridgeAdapter().getPresenterMapper().clear();
            mRowsSupportFragment = null;
        }
        if (mMediaSessionConnector != null) {
            mMediaSessionConnector.setPlayer(null);
            mMediaSessionConnector.setControlDispatcher(null);
            mMediaSessionConnector.setMediaMetadataProvider(null);
            mMediaSessionConnector.setQueueNavigator(null);
            mMediaSessionConnector = null;
        }
        if (mMediaSession != null) {
            mMediaSession.setActive(false);
            mMediaSession.release();
            mMediaSession = null;
        }
        if (mPlayerGlue != null) {
            ((PlaybackTransportRowPresenter) mPlayerGlue.getPlaybackRowPresenter()).setOnActionLongClickedListener(null);
            ((PlaybackTransportRowPresenter) mPlayerGlue.getPlaybackRowPresenter()).setOnActionClickedListener(null);
            mPlayerGlue.getPlayerAdapter().onDetachedFromHost();
            mPlayerGlue.setHost(null);
            mPlayerGlue = null;
        }
        if (mDebugInfoManager != null) {
            mDebugInfoManager.show(false);
            mDebugInfoManager = null;
        }
        mPlayerInitializer.release();
        // Fix access calls when player isn't initialized
        mExoPlayerController.release();
        mPlayer = null;
        mSubtitleManager = null;
        if (mYouTubeOverlay != null) {
            mYouTubeOverlay
                    .player(null)
                    .playerView(null)
                    .performListener(null);
        }
        mDoubleTapPlayerAdapter = null;
    }

    private void createPlayerObjects() {
        // NOTE: position matters!

        createPlayer();

        createPlayerGlue();

        //createSubtitleManager();

        //createDebugManager();

        createMediaSession();
        if (mVinyl != null) mPlayer.addListener(mVinylStateListener);
        if (FGS_EXPERIMENT) {
            mPlayer.addListener(mPlaybackServiceListener);
            BackgroundPlaybackService.updateMediaSession(mPlaybackServiceRequest, getPlaybackSessionToken());
        }

        initializePlayerRows();

        initializeGlobalClock();

        initializeGlobalEndingTime();

        initializePixelRatio();

        initializeDoubleTapHandler();
    }

    private void updatePlaybackService() {
        if (VERSION.SDK_INT < 26) {
            return;
        }

        boolean playing = mPlayer != null && mPlayer.isPlaying();
        if (!BackgroundPlaybackService.isRequested(mPlaybackServiceRequest)) {
            mPlaybackServiceLifecycle.reset();
            if (!playing || !isResumed() || getActivity() == null || getActivity().isFinishing()) {
                return;
            }
            mPlaybackServiceRequest = BackgroundPlaybackService.start(getActivity(), getPlaybackSessionToken());
            if (mPlaybackServiceRequest == 0) {
                return;
            }
        }

        long now = SystemClock.uptimeMillis();
        boolean wasWaiting = mPlaybackServiceLifecycle.isWaiting();
        // Idle, ended, and buffering can all occur before the queue or recovery supplies a source.
        PlaybackServiceLifecycle.Action action = mPlaybackServiceLifecycle.onPlayerState(
                mPlayer != null && mPlayer.getPlayWhenReady(), playing, now);
        switch (action) {
            case KEEP_PLAYING:
                Utils.removeCallbacks(mPlaybackServiceTimeout);
                if (wasWaiting) {
                    BackgroundPlaybackService.logImportance("playbackResumed", mPlaybackServiceRequest);
                }
                break;
            case WAIT_FOR_PLAYBACK:
                if (!wasWaiting) {
                    BackgroundPlaybackService.logImportance("waitingForPlayback", mPlaybackServiceRequest);
                }
                schedulePlaybackServiceTimeout(now);
                break;
            case STOP_PAUSED:
                stopPlaybackService("paused");
                break;
            case STOP_TIMEOUT:
                stopPlaybackService("handoffTimeout");
                break;
        }
    }

    private MediaSessionCompat.Token getPlaybackSessionToken() {
        return mMediaSession != null && mMediaSession.isActive() ? mMediaSession.getSessionToken() : null;
    }

    private void beginPlaybackServiceHandoff() {
        if (!BackgroundPlaybackService.isRequested(mPlaybackServiceRequest)) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (!mPlaybackServiceLifecycle.isWaiting()) {
            BackgroundPlaybackService.logImportance("waitingForPlayback", mPlaybackServiceRequest);
        }
        mPlaybackServiceLifecycle.onPlaybackTransition(now);
        schedulePlaybackServiceTimeout(now);
    }

    private void schedulePlaybackServiceTimeout(long now) {
        Utils.removeCallbacks(mPlaybackServiceTimeout);
        Utils.postDelayed(mPlaybackServiceTimeout, mPlaybackServiceLifecycle.remainingMs(now));
    }

    private void stopPlaybackService(String reason) {
        Utils.removeCallbacks(mPlaybackServiceTimeout);
        mPlaybackServiceLifecycle.reset();
        BackgroundPlaybackService.stop(mPlaybackServiceRequest, reason);
        mPlaybackServiceRequest = 0;
    }

    @Override
    public void onPlaybackRecoveryExhausted() {
        stopPlaybackService("recoveryExhausted");
    }

    private void createPlayer() {
        // Use default or pass your bandwidthMeter here: bandwidthMeter = new DefaultBandwidthMeter.Builder(getContext()).build()
        DefaultTrackSelector trackSelector = new RestoreTrackSelector(new AdaptiveTrackSelection.Factory());
        mExoPlayerController.setTrackSelector(trackSelector);

        DefaultRenderersFactory renderersFactory = new CustomOverridesRenderersFactory(getContext());
        mPlayer = mPlayerInitializer.createPlayer(getContext(), renderersFactory, trackSelector);

        mExoPlayerController.setPlayer(mPlayer);
    }

    private void createPlayerGlue() {
        PlayerAdapter playerAdapter = new LeanbackPlayerAdapter(getContext(), mPlayer, UPDATE_DELAY_MS); // NOTE: possible context memory leak

        OnActionClickedListener playerActionListener = new PlayerActionListener();
        mPlayerGlue = new VideoPlayerGlue(getContext(), playerAdapter, playerActionListener); // NOTE: possible context memory leak
        mPlayerGlue.setHost(new SurfacePlaybackFragmentGlueHost(this));
        mPlayerGlue.setSeekEnabled(true);
        // Static sabr timeline doesn't know the live stream state. Ask the controller when needed (like dash does)
        mPlayerGlue.setLiveStateProvider(mExoPlayerController);
        mPlayerGlue.setControlsOverlayAutoHideEnabled(false); // don't show controls on some player events like play/pause/end
        StoryboardSeekDataProvider.setSeekProvider(mPlayerGlue);
        hideControlsOverlay(true); // fix player ui not synced correctly

        mIsUIAnimationsEnabled = getPlayerTweaksData().isUIAnimationsEnabled();

        mExoPlayerController.setPlayerView(mPlayerGlue);
    }

    private void createSubtitleManager() {
        if (getView() == null || mPlayer == null) {
            return;
        }

        if (mSubtitleManager == null) {
            mSubtitleManager = new SubtitleManager(getView().findViewById(R.id.leanback_subtitles));

            // subs renderer
            if (mPlayer.getTextComponent() != null) {
                mPlayer.getTextComponent().addTextOutput(mSubtitleManager);
            }
        }
    }

    private void createDebugManager() {
        if (getView() == null) {
            return;
        }

        if (mDebugInfoManager == null) {
            mDebugInfoManager = new DebugInfoManager(getView().findViewById(R.id.debug_view_group), mPlayer, mPlayerInitializer);
        }
    }

    private void initializeGlobalClock() {
        if (getView() == null) {
            return;
        }

        DateTimeView clock = getView().findViewById(R.id.global_time);
        clock.showDate(false);
        clock.setVisibility(!getResources().getBoolean(R.bool.edify_hide_wall_clock)
                && getPlayerData().isGlobalClockEnabled() ? View.VISIBLE : View.GONE);
    }

    private void initializeGlobalEndingTime() {
        if (getView() == null) {
            return;
        }

        EndingTimeView endingTime = getView().findViewById(R.id.global_ending_time);
        endingTime.setVisibility(getPlayerData().isGlobalEndingTimeEnabled() ? View.VISIBLE : View.GONE);
    }

    private void initializePixelRatio() {
        setPixelRatio(getPlayerTweaksData().getPixelRatio());
    }

    private void initializeDoubleTapHandler() {
        if (getContext() == null || getView() == null || !Helpers.isTouchSupported(getContext())) {
            return;
        }

        if (mYouTubeOverlay == null) {
            ViewStub youTubeOverlayStub = getView().findViewById(R.id.youtube_overlay_stub);
            if (youTubeOverlayStub != null) {
                mYouTubeOverlay = (YouTubeOverlay) youTubeOverlayStub.inflate();
            } else {
                mYouTubeOverlay = getView().findViewById(R.id.youtube_overlay);
            }
        }

        mDoubleTapPlayerAdapter = new DoubleTapPlayerAdapter(getView());
        mDoubleTapPlayerAdapter.onSingleTap(this::applyTickle);
        mDoubleTapPlayerAdapter.controller(mYouTubeOverlay);
        mYouTubeOverlay
                .player(mPlayer)
                .playerView(mDoubleTapPlayerAdapter)
                .seekSeconds(getPlayerData().getSeekIncrementMs() / 1_000)
                .performListener(new PerformListener() {
            @Override
            public void onAnimationStart() {
                mYouTubeOverlay.setVisibility(View.VISIBLE);
            }

            @Override
            public void onAnimationEnd() {
                mYouTubeOverlay.setVisibility(View.GONE);
            }

            @Override
            public Boolean shouldForward(@NonNull Player player, @NonNull DoubleTapPlayerView playerView, float posX) {
                if (player.getPlaybackState() == PlaybackState.STATE_ERROR ||
                        player.getPlaybackState() == PlaybackState.STATE_NONE ||
                        player.getPlaybackState() == PlaybackState.STATE_STOPPED) {

                    playerView.cancelInDoubleTapMode();
                    return false;
                }

                if (player.getCurrentPosition() > 500 && posX < playerView.getPlayerWidth() * 0.35)
                    return false;

                if (player.getCurrentPosition() < player.getDuration() && posX > playerView.getPlayerWidth() * 0.65)
                    return true;

                return false;
            }
        });
    }

    private void createMediaSession() {
        if (VERSION.SDK_INT <= 19 || getContext() == null) {
            // Fix Android 4.4 bug: java.lang.IllegalArgumentException: MediaButtonReceiver component may not be null
            return;
        }

        // NOTE: No way to disable only a notifications. We need to disable the media session instead.
        boolean disableNotifications = getPlayerTweaksData().isPlaybackNotificationsDisabled();
        mMediaSession = new MediaSessionCompat(getContext().getApplicationContext(), getContext().getPackageName()); // NOTE: mem leak fix (SegmentTimelineElement)
        mMediaSession.setActive(!disableNotifications);
        mMediaSessionConnector = new MediaSessionConnector(mMediaSession);

        try {
            mMediaSessionConnector.setPlayer(mPlayer);
        } catch (NoSuchMethodError e) {
            // Android 9, Sony
            // No virtual method setState(IJFJ)Landroid/media/session/PlaybackState$Builder;
            // in class Landroid/media/session/PlaybackState$Builder;
            return;
        }

        // NOTE: Don't set to null. This won't disable a notifications but makes them empty.
        mMediaSessionConnector.setMediaMetadataProvider(player -> {
            Video video = getVideo();
            if (video == null) {
                return null;
            }

            MediaMetadataCompat.Builder metadataBuilder = new MediaMetadataCompat.Builder();

            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, video.videoId);
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_TITLE, video.getTitleFull());
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, video.getTitleFull());
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_ARTIST, video.getAuthor());
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, Helpers.toString(video.getSecondTitleFull()));
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_ALBUM_ART_URI, video.getCardImageUrl());
            Bitmap artwork = mSessionArtwork.get(video.videoId, sessionArtworkUrl(video));
            if (artwork != null) {
                metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, artwork);
            }
            metadataBuilder.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, getDurationMs());

            return metadataBuilder.build();
        });

        mMediaSessionConnector.setCustomActionProviders(queueModeAction(true), queueModeAction(false));
        mMediaSessionConnector.setQueueNavigator(new BackboneQueueNavigator() {
            @Override
            public long getSupportedQueueNavigatorActions(Player player) {
                return PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS | PlaybackStateCompat.ACTION_SKIP_TO_NEXT;
            }

            @Override
            public void onSkipToPrevious(Player player, ControlDispatcher controlDispatcher) {
                mPlaybackPresenter.onPreviousClicked();
            }

            @Override
            public void onSkipToNext(Player player, ControlDispatcher controlDispatcher) {
                mPlaybackPresenter.onNextClicked();
            }
        });

        // Fix exoplayer pause when switching AFR. The code seems buggy.
        mMediaSessionConnector.setControlDispatcher(new DefaultControlDispatcher() {
            @Override
            public boolean dispatchStop(Player player, boolean reset) {
                if (player != mPlayer || mPlaybackDismissal.isRequested()) return false;
                return mPlaybackPresenter.dismissPlayback(PlaybackFragment.this, () ->
                        mPlaybackDismissal.dismiss(() -> {
                            android.util.Log.i(EdifyAudioLog.TAG, "mediaSessionDismissPlayback");
                            // Silence immediately while keeping the position for the normal release save.
                            player.setPlayWhenReady(false);
                        }, PlaybackFragment.this::releasePlayer, () -> {
                            if (getActivity() instanceof PlaybackActivity) {
                                ((PlaybackActivity) getActivity()).finishFromMediaSession();
                            } else {
                                onFinish();
                            }
                        }));
            }

            @Override
            public boolean dispatchSetPlayWhenReady(Player player, boolean playWhenReady) {
                // Fix exoplayer pause after activity is resumed (AFR switching).
                // It's tied to activity state transitioning because window has different mode.
                // NOTE: may be a problems with background playback or bluetooth button events
                if (System.currentTimeMillis() - getPlayerData().getAfrSwitchTimeMs() < 5_000) {
                    return false;
                }

                boolean dispatched = super.dispatchSetPlayWhenReady(player, playWhenReady);
                if (dispatched && !playWhenReady) {
                    stopPlaybackService("paused");
                }
                return dispatched;
            }
        });
    }

    private MediaSessionConnector.CustomActionProvider queueModeAction(boolean shuffle) {
        String action = shuffle ? QUEUE_SHUFFLE_ACTION : QUEUE_REPEAT_ACTION;
        return new MediaSessionConnector.CustomActionProvider() {
            @Override
            public PlaybackStateCompat.CustomAction getCustomAction(Player player) {
                Video video = getVideo();
                if (video == null || video != mPlaybackPresenter.getVideo()
                        || mPlaybackPresenter.getPlayer() != PlaybackFragment.this) return null;
                VideoLoaderController loader = mPlaybackPresenter.getController(VideoLoaderController.class);
                int mode = shuffle ? loader.getSessionShuffleMode() : loader.getSessionRepeatMode();
                if (mode == VideoLoaderController.QUEUE_MODE_UNAVAILABLE
                        || (!shuffle && !player.isCurrentWindowSeekable())) return null;

                Bundle extras = new Bundle();
                extras.putInt(QUEUE_MODE, mode);
                extras.putString(QUEUE_MEDIA_ID, video.videoId);
                extras.putString(QUEUE_PLAYLIST_ID, video.getPlaylistId());
                int title = shuffle ? com.liskovsoft.smartyoutubetv2.common.R.string.repeat_mode_shuffle
                        : com.liskovsoft.smartyoutubetv2.common.R.string.action_repeat_mode;
                int icon = shuffle ? com.liskovsoft.smartyoutubetv2.common.R.drawable.action_mode_shuffle
                        : com.liskovsoft.smartyoutubetv2.common.R.drawable.action_mode_one;
                return new PlaybackStateCompat.CustomAction.Builder(action, getString(title), icon)
                        .setExtras(extras).build();
            }

            @Override
            public void onCustomAction(Player player, ControlDispatcher dispatcher, String action, Bundle extras) {
                Video video = getVideo();
                if (video == null || video != mPlaybackPresenter.getVideo() || extras == null
                        || mPlaybackPresenter.getPlayer() != PlaybackFragment.this
                        || !Objects.equals(video.videoId, extras.getString(QUEUE_MEDIA_ID))
                        || !Objects.equals(video.getPlaylistId(), extras.getString(QUEUE_PLAYLIST_ID))) return;

                VideoLoaderController loader = mPlaybackPresenter.getController(VideoLoaderController.class);
                if (shuffle) {
                    loader.toggleSessionShuffle();
                } else if (player.isCurrentWindowSeekable()) {
                    loader.cycleSessionRepeat();
                }
            }
        };
    }

    private void initializePlayerRows() {
        mRowsSupportFragment = (RowsSupportFragment) getChildFragmentManager().findFragmentById(
                R.id.playback_controls_dock);

        /*
         * To add a new row to the mPlayerAdapter and not lose the controls row that is provided by the
         * glue, we need to compose a new row with the controls row and our related videos row.
         *
         * We start by creating a new {@link ClassPresenterSelector}. Then add the controls row from
         * the media player glue, then add the related videos row.
         */
        ClassPresenterSelector presenterSelector = new ClassPresenterSelector();
        presenterSelector.addClassPresenter(
                mPlayerGlue.getControlsRow().getClass(), mPlayerGlue.getPlaybackRowPresenter());
        presenterSelector.addClassPresenter(ListRow.class, mRowPresenter);

        mRowsAdapter = new ArrayObjectAdapter(presenterSelector);

        // player controls row
        mRowsAdapter.add(mPlayerGlue.getControlsRow());

        setAdapter(mRowsAdapter);
    }

    private void initPresenters() {
        mRowPresenter = new CustomListRowPresenter() {
            @Override
            protected void onBindRowViewHolder(RowPresenter.ViewHolder holder, Object item) {
                super.onBindRowViewHolder(holder, item);

                focusPendingSuggestedItem(holder);
            }

            @Override
            protected void onRowViewSelected(RowPresenter.ViewHolder holder, boolean selected) {
                super.onRowViewSelected(holder, selected);

                updatePlayerBackground();

                // Don't select the pending item here because multiple items will be focused.
                //if (selected) {
                //    focusPendingSuggestedItem();
                //}
            }
        };
        mRowPresenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS));

        mCardPresenter = new VideoCardPresenter();
        mShortsPresenter = new ShortsCardPresenter();
    }

    private void setupEventListeners() {
        setOnItemViewClickedListener(new ItemViewClickedListener());
        setOnItemViewSelectedListener(new ItemViewSelectedListener());
        mCardPresenter.setOnItemViewLongPressedListener(new ItemViewLongPressedListener());
        mShortsPresenter.setOnItemViewLongPressedListener(new ItemViewLongPressedListener());
    }

    private final class ItemViewLongPressedListener implements OnItemLongPressedListener {
        @Override
        public void onItemLongPressed(
                Presenter.ViewHolder itemViewHolder,
                Object item) {

            if (item instanceof Video) {
                mPlaybackPresenter.onSuggestionItemLongClicked((Video) item);
            }
        }
    }

    private final class ItemViewClickedListener implements androidx.leanback.widget.OnItemViewClickedListener {
        @Override
        public void onItemClicked(
                Presenter.ViewHolder itemViewHolder,
                Object item,
                RowPresenter.ViewHolder rowViewHolder,
                Row row) {

            if (item instanceof Video) {
                mPlaybackPresenter.onSuggestionItemClicked((Video) item);
            }
        }
    }

    private final class ItemViewSelectedListener implements OnItemViewSelectedListener {
        @Override
        public void onItemSelected(Presenter.ViewHolder itemViewHolder, Object item,
                                   RowPresenter.ViewHolder rowViewHolder, Row row) {
            if (item instanceof Video) {
                mBackgroundManager.setBackgroundFrom((Video) item);

                checkScrollEnd((Video)item);
            }
        }

        private void checkScrollEnd(Video item) {
            for (VideoGroupObjectAdapter adapter : mVideoGroupAdapters.values()) {
                int index = adapter.indexOf(item);

                if (index != -1) {
                    int size = adapter.size();
                    if (index > (size - 4)) {
                        mPlaybackPresenter.onScrollEnd(item);
                    }
                    break;
                }
            }
        }
    }

    private class PlayerActionListener implements VideoPlayerGlue.OnActionClickedListener {
        @Override
        public void onPrevious() {
            mPlaybackPresenter.onPreviousClicked();
        }

        @Override
        public void onNext() {
            mPlaybackPresenter.onNextClicked();
        }

        @Override
        public void onPlay() {
            mPlaybackPresenter.onPlayClicked();
        }

        @Override
        public void onPause() {
            mPlaybackPresenter.onPauseClicked();
        }

        @Override
        public void onAction(int actionId, int actionIndex) {
            mPlaybackPresenter.onButtonClicked(actionId, actionIndex);
        }

        @Override
        public void onLongAction(int actionId, int actionIndex) {
            mPlaybackPresenter.onButtonLongClicked(actionId, actionIndex);
        }

        @Override
        public void onTopEdgeFocused() {
            showOverlay(false);
        }

        @Override
        public boolean onKeyDown(int keyCode) {
            return mPlaybackPresenter.onKeyDown(keyCode);
        }
    }

    private void updateSessionArtwork(Video video) {
        if (mMediaSessionConnector == null || getContext() == null) {
            return;
        }

        String url = sessionArtworkUrl(video);
        if (!mSessionArtwork.select(url == null ? null : video.videoId, url)) {
            return;
        }

        clearArtworkTarget();
        // Publish the new item immediately so clients can clear the old image.
        mMediaSessionConnector.invalidateMediaSessionMetadata();
        PlaybackArtwork.Request request = mSessionArtwork.request();
        if (request == null) {
            return;
        }

        if (mSessionArtworkLoader == null) {
            mSessionArtworkLoader = Glide.with(getContext().getApplicationContext());
        }
        mSessionArtworkTarget = new CustomTarget<Bitmap>(SESSION_ARTWORK_SIZE, SESSION_ARTWORK_SIZE) {
            @Override
            public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                if (mMediaSessionConnector != null && mSessionArtwork.isCurrent(request)) {
                    // Session snapshots can outlive the target and Glide may reuse its bitmap.
                    mSessionArtwork.complete(request, resource.copy(Bitmap.Config.ARGB_8888, false));
                    mMediaSessionConnector.invalidateMediaSessionMetadata();
                }
            }

            @Override
            public void onLoadCleared(@Nullable Drawable placeholder) {
            }
        };
        mSessionArtworkLoader.asBitmap()
                .load(request.url)
                .centerCrop()
                .disallowHardwareConfig()
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .into(mSessionArtworkTarget);
    }

    private void clearArtworkTarget() {
        if (mSessionArtworkTarget != null) {
            mSessionArtworkLoader.clear(mSessionArtworkTarget);
            mSessionArtworkTarget = null;
        }
    }

    private static String sessionArtworkUrl(Video video) {
        if (video == null || TextUtils.isEmpty(video.videoId)) {
            return null;
        }
        String url = video.getCardImageUrl();
        if (!TextUtils.isEmpty(url)) {
            return url;
        }
        return YOUTUBE_VIDEO_ID.matcher(video.videoId).matches()
                ? "https://i.ytimg.com/vi/" + video.videoId + "/mqdefault.jpg" : null;
    }

    // Begin Ui events

    @Override
    public void setVideo(Video video) {
        Video previous = getVideo();
        mExoPlayerController.setVideo(video);
        if (mVinyl != null) mVinyl.onVideoSet(video);
        updateSessionArtwork(video);
        if (previous != video && mMediaSessionConnector != null) {
            mMediaSessionConnector.invalidateMediaSessionPlaybackState();
        }

        if (mPlayerGlue != null && video != null) {
            // Preserve player formatting
            String playbackTitle = video.getPlaybackTitle();
            mPlayerGlue.setTitle(playbackTitle != null ? playbackTitle : "...");
            mPlayerGlue.setSubtitle(video.getSecondTitleFull() != null ? createSubtitle(video) : "...");
            mPlayerGlue.setVideo(video);
        }
    }

    @Override
    public void showBackground(String url) {
        mBackgroundManager.showBackground(url);
    }

    @Override
    public void showBackgroundColor(int colorResId) {
        mBackgroundManager.showBackgroundColor(colorResId);
    }

    private CharSequence createSubtitle(Video video) {
        CharSequence result = video.getSecondTitleFull();

        if (getContext() != null && video.isLive) {
            result = TextUtils.concat( result, " ", Video.TERTIARY_TEXT_DELIM, " ", Utils.color(getContext().getString(R.string.badge_live), ContextCompat.getColor(getContext(), R.color.red)));
        }

        if (getContext() != null && video.likeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", video.likeCount, Helpers.NON_BREAKING_SPACE, Helpers.THUMB_UP); // color of thumb cannot be changed
        }

        if (getContext() != null && !com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites.isEnabled(getContext())
                && video.dislikeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", video.dislikeCount, Helpers.NON_BREAKING_SPACE, Helpers.THUMB_DOWN); // color of thumb cannot be changed
        }

        if (getContext() != null && video.subscriberCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", video.subscriberCount.replace(" ", Helpers.NON_BREAKING_SPACE));
        }

        return result;
    }

    private CharSequence createNextTitle(Video video) {
        CharSequence result = null;

        if (video != null) {
            result = YouTubeHelper.createInfo(video.getTitle(), video.getAuthor());
        }

        return result;
    }

    @Override
    public void loadStoryboard() {
        if (mPlayerGlue.getSeekProvider() instanceof StoryboardSeekDataProvider) {
            ((StoryboardSeekDataProvider) mPlayerGlue.getSeekProvider()).init(getVideo(), mExoPlayerController.getDurationMs());
        }
    }

    @Override
    public void setTitle(String title) {
        mPlayerGlue.setTitle(title);
    }

    @Override
    public void showProgressBar(boolean show) {
        if (getProgressBarManager() == null) {
            return;
        }

        // Fix interrupted progress (by suggestions, etc). The video player can handle these states correctly.
        if (mExoPlayerController.isLoading() || mExoPlayerController.isBuffering()) {
            return;
        }

        if (show) {
            getProgressBarManager().show();
        } else {
            getProgressBarManager().hide();
        }
    }

    @Override
    public void setSeekBarSegments(List<SeekBarSegment> segments) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setSeekBarSegments(segments);
        }
    }

    @Override
    public void updateEndingTime() {
        if (getView() != null) {
            EndingTimeView endingTime = getView().findViewById(R.id.global_ending_time);
            endingTime.update();
        }
    }

    @Override
    public void setChatReceiver(ChatReceiver chatReceiver) {
        if (getView() != null) {
            LiveChatView liveChat = getView().findViewById(R.id.live_chat);
            liveChat.setChatReceiver(chatReceiver);
        }
    }

    // End Ui events

    // Begin Engine Events

    @Override
    public void openSabr(MediaItemFormatInfo formatInfo) {
        mExoPlayerController.openSabr(formatInfo);
    }

    @Override
    public void openDash(MediaItemFormatInfo formatInfo) {
        mExoPlayerController.openDash(formatInfo);
    }

    @Override
    public void openDash(InputStream dashManifest) {
        mExoPlayerController.openDash(dashManifest);
    }

    @Override
    public void openDashUrl(String dashManifestUrl) {
        mExoPlayerController.openDashUrl(dashManifestUrl);
    }

    @Override
    public void openHlsUrl(String hlsPlaylistUrl) {
        mExoPlayerController.openHlsUrl(hlsPlaylistUrl);
    }

    @Override
    public void openUrlList(List<String> urlList) {
        mExoPlayerController.openUrlList(urlList);
    }

    @Override
    public void openMerged(MediaItemFormatInfo formatInfo, String hlsPlaylistUrl) {
        mExoPlayerController.openMerged(formatInfo, hlsPlaylistUrl);
    }

    @Override
    public void openMerged(InputStream dashManifest, String hlsPlaylistUrl) {
        mExoPlayerController.openMerged(dashManifest, hlsPlaylistUrl);
    }

    @Override
    public long getPositionMs() {
        return mExoPlayerController.getPositionMs();
    }

    @Override
    public void setPositionMs(long positionMs) {
        mExoPlayerController.setPositionMs(positionMs);
    }

    @Override
    public long getDurationMs() {
        return mExoPlayerController.getDurationMs();
    }

    @Override
    public void setPlayWhenReady(boolean play) {
        if (play) TikTokDestination.yieldToYouTube();
        mExoPlayerController.setPlayWhenReady(play);
        if (!play) {
            stopPlaybackService("paused");
        }
    }

    @Override
    public void pauseForPlaybackTransition() {
        beginPlaybackServiceHandoff();
        mExoPlayerController.setPlayWhenReady(false);
    }

    @Override
    public boolean getPlayWhenReady() {
        return mExoPlayerController.getPlayWhenReady();
    }

    @Override
    public boolean isPlaying() {
        return mExoPlayerController.isPlaying();
    }

    @Override
    public boolean isLoading() {
        return mExoPlayerController.isLoading();
    }

    @Override
    public List<FormatItem> getVideoFormats() {
        return mExoPlayerController.getVideoFormats();
    }

    @Override
    public List<FormatItem> getAudioFormats() {
        return mExoPlayerController.getAudioFormats();
    }

    @Override
    public List<FormatItem> getSubtitleFormats() {
        return mExoPlayerController.getSubtitleFormats();
    }

    @Override
    public void setFormat(FormatItem formatItem) {
        // Android 4.4 fix for format selection dialog (player destroyed when dialog is focused)
        mExoPlayerController.selectFormat(formatItem);
    }

    @Override
    public FormatItem getVideoFormat() {
        return mExoPlayerController.getVideoFormat();
    }

    @Override
    public FormatItem getAudioFormat() {
        return mExoPlayerController.getAudioFormat();
    }

    @Override
    public FormatItem getSubtitleFormat() {
        return mExoPlayerController.getSubtitleFormat();
    }

    @Override
    public boolean isEngineInitialized() {
        return mPlayer != null;
    }

    @Override
    public void blockEngine(boolean block) {
        if (mIsEngineBlocked != block) {
            android.util.Log.i(EdifyAudioLog.TAG, "retainEngine=" + block
                    + " fragment=" + EdifyAudioLog.id(this));
        }
        mIsEngineBlocked = block;
    }

    @Override
    public boolean isEngineBlocked() {
        return mIsEngineBlocked;
    }

    @Override
    public boolean isInPIPMode() {
        PlaybackActivity playbackActivity = (PlaybackActivity) getActivity();

        if (playbackActivity == null) {
            return false;
        }

        // Old api fix
        return playbackActivity.isInPipMode();
    }

    @Override
    public boolean containsMedia() {
        return mExoPlayerController.containsMedia();
    }

    @Override
    public float getSpeed() {
        return mExoPlayerController.getSpeed();
    }

    @Override
    public void setSpeed(float speed) {
        if (usesMusicSpeedControls()) mExoPlayerController.restoreSpeed(speed);
        else mExoPlayerController.setSpeed(speed);
        // NOTE: Real speed isn't changed immediately, so use supplied speed data
        setButtonState(R.id.action_video_speed, speed != 1.0f ? PlayerUI.BUTTON_ON : PlayerUI.BUTTON_OFF);
    }

    @Override
    public void setUserSpeed(float speed) {
        if (!usesMusicSpeedControls()) {
            if (!com.liskovsoft.smartyoutubetv2.common.prefs.EdifySpeedLock.isLocked(getContext())) setSpeed(speed);
            return;
        }
        if (mExoPlayerController.setUserSpeed(speed, false)) {
            setButtonState(R.id.action_video_speed, speed != 1f ? PlayerUI.BUTTON_ON : PlayerUI.BUTTON_OFF);
        }
    }

    private boolean usesMusicSpeedControls() {
        Video video = getVideo();
        return mVinyl != null || (video != null && video.belongsToMusic());
    }

    void resetSpeedForLock() {
        if (mExoPlayerController.setUserSpeed(1f, true)) {
            Video video = getVideo();
            PlayerData.instance(getContext()).setSpeed(video == null ? null : video.channelId, 1f);
            setButtonState(R.id.action_video_speed, PlayerUI.BUTTON_OFF);
        }
    }

    @Override
    public float getPitch() {
        return mExoPlayerController.getPitch();
    }

    @Override
    public void setPitch(float pitch) {
        mExoPlayerController.setPitch(pitch);
    }

    @Override
    public float getVolume() {
        return mExoPlayerController.getVolume();
    }

    @Override
    public void setVolume(float volume) {
        mExoPlayerController.setVolume(volume);
    }

    @Override
    public int getResizeMode() {
        return getResize();
    }

    @Override
    public void setResizeMode(int mode) {
        setResize(mode);
    }

    @Override
    public void setZoomPercents(int percents) {
        setZoom(percents);
    }

    @Override
    public void setAspectRatio(float ratio) {
        setAspect(ratio);
    }

    @Override
    public void setRotationAngle(int angle) {
        setRotation(angle);
    }

    @Override
    public void setVideoFlipEnabled(boolean enabled) {
        setFlipEnabled(enabled);
    }

    @Override
    public void setVideoGravity(int gravity) {
        setGravity(gravity);
    }

    @Override
    public Throwable getUnthrownError() {
        return mExoPlayerController.getUnthrownError();
    }

    // End Engine Events

    @Override
    public void onDestroyView() {
        if (mVinyl != null) mVinyl.clear();
        mVinyl = null;
        super.onDestroyView();
    }

    long vinylBufferedPosition() {
        return mPlayer != null ? mPlayer.getBufferedPosition() : 0;
    }

    boolean toggleVinylPlayback() {
        if (mPlayer == null) return false;
        boolean play = !getPlayWhenReady();
        if (play) mPlaybackPresenter.onPlayClicked();
        else mPlaybackPresenter.onPauseClicked();
        setPlayWhenReady(play);
        return true;
    }

    boolean canSeekVinyl() {
        return mPlayer != null && mPlayer.isCurrentWindowSeekable() && !mExoPlayerController.isSeekBlocked();
    }

    boolean consumeVinylBack() {
        return mVinyl != null && mVinyl.consumeBack();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        Log.d(TAG, "Destroying PlaybackFragment...");

        // Fix situations when engine didn't properly destroyed.
        // E.g. after closing dialogs.
        releasePlayer();

        if (mPlaybackPresenter.getView() == this) {
            mPlaybackPresenter.onViewDestroyed();
        }
    }

    @Override
    public Video getVideo() {
        if (mExoPlayerController == null) {
            return null;
        }

        return mExoPlayerController.getVideo();
    }

    @Override
    public void finish() {
        LeanbackActivity activity = getLeanbackActivity();

        if (activity != null) {
            activity.finish();
        }
    }

    /**
     * Force finish (PIP etc)
     */
    @Override
    public void finishReally() {
        LeanbackActivity activity = getLeanbackActivity();

        if (activity != null) {
            activity.finishReally();
        }
    }

    @Override
    public boolean isOverlayShown() {
        return isControlsOverlayVisible();
    }

    @Override
    public boolean isSuggestionsShown() {
        return isControlsOverlayVisible() && getPlayerRowIndex() != 0;
    }

    @Override
    public boolean isControlsShown() {
        return isControlsOverlayVisible() && getPlayerRowIndex() == 0;
    }

    @Override
    public void showControlsOverlay(boolean runAnimation) {
        if (mVinyl != null) return;
        super.showControlsOverlay(mIsUIAnimationsEnabled);

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (mIsControlsShownPreviously != null && mIsControlsShownPreviously) {
            return;
        }

        updatePlayerBackground();

        if (mPlayerGlue != null) {
            mPlayerGlue.setControlsVisibility(true);
        }

        if (mPlaybackPresenter != null) {
            mPlaybackPresenter.onControlsShown(true);
        }

        mIsControlsShownPreviously = true;
    }

    @Override
    public void hideControlsOverlay(boolean runAnimation) {
        super.hideControlsOverlay(mIsUIAnimationsEnabled);

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (mIsControlsShownPreviously != null && !mIsControlsShownPreviously) {
            return;
        }

        if (mPlayerGlue != null) {
            mPlayerGlue.setControlsVisibility(false);
        }

        if (mPlaybackPresenter != null) {
            mPlaybackPresenter.onControlsShown(false);
        }

        mIsControlsShownPreviously = false;
    }

    /**
     * Show controls or suggestions: depending what has been shown last.
     */
    @Override
    public void showOverlay(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        if (show) {
            showControlsOverlay(true);
        } else {
            hideControlsOverlay(true);
        }
    }

    @Override
    public void showSuggestions(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        showOverlay(show);

        if (show && !isSuggestionsShown() && !isSuggestionsEmpty()) {
            setPlayerRowIndex(1);
        }
    }

    /**
     * The same as {@link #showOverlay(boolean)} but scrolls from suggestions to controls if needed.
     */
    @Override
    public void showControls(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        showOverlay(show);

        setPlayerRowIndex(0);
    }

    @Override
    public int getButtonState(int buttonId) {
        if (mPlayerGlue == null) {
            return -1;
        }

        return mPlayerGlue.getButtonState(buttonId);
    }

    @Override
    public void setButtonState(int buttonId, int buttonState) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setButtonState(buttonId, buttonState);
        }
        if (buttonId == com.liskovsoft.smartyoutubetv2.common.R.id.action_repeat && mMediaSessionConnector != null) {
            mMediaSessionConnector.invalidateMediaSessionPlaybackState();
        }
    }

    @Override
    public void setChannelIcon(String iconUrl) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setChannelIcon(iconUrl);
        }
    }

    @Override
    public void setSeekPreviewTitle(String title) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setSeekPreviewTitle(title); // seeking ui
            // NOTE: setBody re-renders ui on change
            //mPlayerGlue.setBody(title); // full ui
        }
    }

    @Override
    public void setNextTitle(Video nextVideo) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setNextTitle(createNextTitle(nextVideo));
        }
    }

    @Override
    public void showDebugInfo(boolean show) {
        createDebugManager();
        if (mDebugInfoManager != null) {
            mDebugInfoManager.show(show);
        }
    }

    @Override
    public void showSubtitles(boolean show) {
        createSubtitleManager();
        if (mSubtitleManager != null) {
            mSubtitleManager.show(show);
        }
    }

    public boolean isDebugInfoShown() {
        createDebugManager();
        return mDebugInfoManager != null && mDebugInfoManager.isShown();
    }

    @Override
    public void updateSuggestions(VideoGroup group) {
        if (mRowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.");
            return;
        }

        if (group == null || group.isEmpty()) {
            Log.e(TAG, "Suggestions row is empty!");
            return;
        }

        if (group.getAction() == VideoGroup.ACTION_SYNC) {
            VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());
            if (adapter != null) {
                adapter.sync(group);
            }
            return;
        } else if (group.getAction() == VideoGroup.ACTION_REPLACE) {
            VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());
            if (adapter != null) {
                adapter.clear();
                adapter.add(group);
                return;
            }
        }

        VideoGroupObjectAdapter existingAdapter = GridFragmentHelper.findRelatedAdapter(mVideoGroupAdapters, group, this::freeze);

        if (existingAdapter == null) {
            HeaderItem rowHeader = new HeaderItem(group.getTitle());
            int videoGroupId = group.getId(); // Create unique int from category.

            VideoGroupObjectAdapter videoGroupAdapter = new VideoGroupObjectAdapter(group, group.isShorts() ? mShortsPresenter : mCardPresenter);

            mVideoGroupAdapters.put(videoGroupId, videoGroupAdapter);

            ListRow row = new ListRow(rowHeader, videoGroupAdapter);

            int newPosition = group.getPosition() + SUGGESTIONS_START_INDEX;
            if (group.getPosition() == -1 || newPosition > mRowsAdapter.size()) {
                mRowsAdapter.add(row);
            } else {
                mRowsAdapter.add(newPosition, row);
            }
        } else {
            Log.d(TAG, "Continue row %s %s", group.getTitle(), System.currentTimeMillis());

            freeze(true);

            existingAdapter.add(group); // continue

            freeze(false);
        }
    }

    @Override
    public void removeSuggestions(VideoGroup group) {
        if (group == null) {
            return;
        }

        VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());

        if (adapter != null) {
            adapter.remove(group);

            if (adapter.isEmpty()) {
                int position = getSuggestionsIndex(group);
                if (position != -1) {
                    mVideoGroupAdapters.remove(group.getId());
                    mRowsAdapter.removeItems(position + SUGGESTIONS_START_INDEX, 1);
                }
            }
        }
    }

    @Override
    public int getSuggestionsIndex(VideoGroup group) {
        if (mRowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.");
            return -1;
        }

        VideoGroupObjectAdapter existingAdapter = mVideoGroupAdapters.get(group.getId());

        int index = getRowAdapterIndex(existingAdapter);

        return index != -1 ? index - SUGGESTIONS_START_INDEX : -1;
    }

    private int getRowAdapterIndex(VideoGroupObjectAdapter adapter) {
        int index = -1;

        for (int i = 0; i < mRowsAdapter.size(); i++) {
            Object row = mRowsAdapter.get(i);

            if (row instanceof ListRow) {
                ObjectAdapter current = ((ListRow) row).getAdapter();

                if (current == adapter) {
                    index = mRowsAdapter.indexOf(row);
                    break;
                }
            }
        }

        return index;
    }

    @Override
    public VideoGroup getSuggestionsByIndex(int rowIndex) {
        if (getVideo() == null || !getVideo().hasVideo()) {
            return null;
        }

        // NOTE: skip first row. It's PlaybackControlsRow
        int realIndex = rowIndex + SUGGESTIONS_START_INDEX;
        Object row = mRowsAdapter != null && mRowsAdapter.size() > realIndex ? mRowsAdapter.get(realIndex) : null;

        VideoGroup result = null;

        if (row instanceof ListRow) {
            VideoGroupObjectAdapter adapter = (VideoGroupObjectAdapter) ((ListRow) row).getAdapter();
            result = VideoGroup.from(adapter.getAll());
        }

        return result;
    }

    @Override
    public void focusSuggestedItem(int index) {
        if (mRowsSupportFragment != null) {
            ViewHolder vh = mRowsSupportFragment.getRowViewHolder(SUGGESTIONS_START_INDEX);
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh instanceof ListRowPresenter.ViewHolder) {
                ((ListRowPresenter.ViewHolder) vh).getGridView().setSelectedPosition(index);
            }
        }
    }

    @Override
    public void focusSuggestedItem(Video video) {
        if (mPendingFocus != null || video == null || video.getGroup() == null) {
            return;
        }

        mPendingFocus = video;

        focusPendingSuggestedItem(null);
    }

    private void focusPendingSuggestedItem(ViewHolder holder) {
        if (mPendingFocus == null || mPendingFocus.getGroup() == null || mRowsSupportFragment == null) {
            return;
        }

        VideoGroupObjectAdapter existingAdapter = mVideoGroupAdapters.get(mPendingFocus.getGroup().getId());

        if (existingAdapter == null) {
            mPendingFocus = null; // probably a leftover from the previous player instance
            return;
        }

        ViewHolder rowViewHolder;

        if (holder != null && holder.getRow() instanceof ListRow && ((ListRow) holder.getRow()).getAdapter() == existingAdapter) {
            rowViewHolder = holder;
        } else {
            int rowIndex = getRowAdapterIndex(existingAdapter);
            rowViewHolder = mRowsSupportFragment.getRowViewHolder(rowIndex);
        }

        // Skip PlaybackRowPresenter.ViewHolder
        if (rowViewHolder instanceof ListRowPresenter.ViewHolder) {
            int index = existingAdapter.indexOf(mPendingFocus);
            ((ListRowPresenter.ViewHolder) rowViewHolder).getGridView().setSelectedPosition(index);
            mPendingFocus = null;
        }
    }

    @Override
    public void resetSuggestedPosition() {
        setPlayerRowIndex(0);
    }

    @Override
    public void clearSuggestions() {
        if (mRowsAdapter != null && mRowsAdapter.size() > 1) {
            mRowsAdapter.removeItems(SUGGESTIONS_START_INDEX, mRowsAdapter.size() - 1);
        }

        mVideoGroupAdapters.clear();
        mPendingFocus = null;
    }

    @Override
    public boolean isSuggestionsEmpty() {
        // Ignore first row. It's player controls row.
        return mRowsAdapter == null || mRowsAdapter.size() <= SUGGESTIONS_START_INDEX;
    }

    /**
     * Disable scrolling on partially updated rows. This prevent controls from misbehaving.
     */
    private void freeze(boolean freeze) {
        // Disable scrolling on partially updated rows. This prevent controls from misbehaving.
        if (mRowPresenter != null && mRowsSupportFragment != null) {
            ViewHolder vh = mRowsSupportFragment.getRowViewHolder(mRowsSupportFragment.getSelectedPosition());
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh instanceof ListRowPresenter.ViewHolder) {
                mRowPresenter.freeze(vh, freeze);
            }
        }
    }

    /* End PlayerController */

    private LeanbackActivity getLeanbackActivity() {
        return (LeanbackActivity) getActivity();
    }

    /**
     * Simply recreates exoplayer objects (silently) if prev track (current from this perspective) isn't empty<br/>
     * Fixes video artifacts when switching to the next video.<br/>
     * Also could help with memory leaks(??)<br/>
     * Without this also you'll have problems with track quality switching(??).
     */
    @Override
    public void resetPlayerState() {
        mExoPlayerController.resetPlayerState();
        // Hide last frame of the previous video
        showBackgroundColor(R.color.player_background);
        setChatReceiver(null);
        setSeekBarSegments(null);
        setSeekPreviewTitle(null);
    }

    @Override
    public boolean isEmbed() {
        return false;
    }

    @Override
    public boolean isEmbedMuted() {
        return false;
    }

    /**
     * PIP mode fix
     */
    private void showHideWidgets(boolean show) {
        View root = getView();

        if (root != null) {
            View overlay = root.findViewById(R.id.player_overlay_wrapper);

            if (overlay != null) {
                overlay.setVisibility(show ? View.VISIBLE : View.GONE);
            }

            View liveChat = root.findViewById(R.id.live_chat_wrapper);

            if (liveChat != null) {
                liveChat.setVisibility(show ? View.VISIBLE : View.GONE);
            }
        }
    }

    /**
     * UI couldn't be properly displayed in PIP mode<br/>
     * Also UI may auto hide if user holds seek (< or > buttons).
     */
    private boolean forbidShowOverlay(boolean show) {
        boolean showUiInPip = show && isInPIPMode();
        boolean hideUiSeeking = !show && mPlayerGlue != null && mPlayerGlue.isSeeking();
        return showUiInPip || hideUiSeeking;
    }

    private MainUIData getMainUIData() {
        return MainUIData.instance(getContext());
    }

    private PlayerData getPlayerData() {
        return PlayerData.instance(getContext());
    }

    private PlayerTweaksData getPlayerTweaksData() {
        return PlayerTweaksData.instance(getContext());
    }
}
