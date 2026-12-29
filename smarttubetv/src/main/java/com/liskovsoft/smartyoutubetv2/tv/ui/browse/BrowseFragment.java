package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyBrowseGradient;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import com.liskovsoft.smartyoutubetv2.common.utils.EdifyStartup;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.app.HeadersSupportFragment;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.BrowseFrameLayout;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.PageRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.PresenterSelector;
import androidx.leanback.widget.TitleHelper;
import androidx.leanback.widget.VerticalGridView;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalPlaylists;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.SectionMenuPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.search.tags.SearchTagsFragment;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.BuildConfig;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokDestination;
import com.liskovsoft.smartyoutubetv2.tv.presenter.IconHeaderItemPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.LocalLikesFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.LocalPlaylistsFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.dialog.ErrorDialogFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.headers.ExtendedHeadersSupportFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse.NavigateTitleView;

import java.util.HashMap;
import java.util.Map;

/*
 * Main class to show BrowseFragment with header and rows of videos
 */
public class BrowseFragment extends BrowseSupportFragment implements BrowseView, EdifyHorizontalNavigation.Actions {
    private static final String TAG = BrowseFragment.class.getSimpleName();
    private static final String NAV_TAG = "EdifyNavPageRow";
    private ArrayObjectAdapter mSectionRowAdapter;
    private BrowsePresenter mBrowsePresenter;
    private Map<Integer, BrowseSection> mSections;
    private BrowseSectionFragmentFactory mSectionFragmentFactory;
    private Handler mHandler;
    private ProgressBarManager mProgressBarManager;
    private boolean mIsFragmentCreated;
    private boolean mFocusOnContent;
    private CrashRestorer mCrashRestorer;
    private EdifyHorizontalNavigation mNavigation;
    private EdifyNowPlayingButton mNowPlaying;
    private View mHeaderProfile;
    private EdifySettingsOrb mHeaderSettings;
    private PlaybackPresenter mHeaderPlayback;
    private final Runnable mRefreshNowPlaying = () -> {
        if (mNowPlaying == null || mHeaderPlayback == null) return;
        boolean restore = mNowPlaying.hasFocus();
        mNowPlaying.update(mHeaderPlayback.getReturnableVideo(), mHeaderPlayback.isPlaying());
        if (restore && mNowPlaying.getVisibility() != View.VISIBLE) focusActiveNavigationTab();
    };
    private final Runnable mHeaderPlaybackChanged = () -> {
        mHandler.removeCallbacks(mRefreshNowPlaying);
        mHandler.post(mRefreshNowPlaying);
    };
    private boolean mHorizontalBrowse;
    private static final String SEARCH_TAG = "edify-search";
    private boolean mSearchOpen;
    private FrameLayout mSearchDock;
    private TikTokDestination mTikToks;
    private EdifySectionAtmosphere mAtmosphere;
    private final TikTokResumeFocus mTikTokResumeFocus = new TikTokResumeFocus();
    private ViewTreeObserver.OnPreDrawListener mTikTokFocusPreDraw;
    private ViewTreeObserver.OnWindowFocusChangeListener mTikTokWindowFocus;
    private boolean mOpeningYouTubeFromTikTok;
    private View mBrowseDock;
    private Integer mRestoreTabFocus;
    private int mPendingEntry = -1;
    private ViewTreeObserver.OnGlobalLayoutListener mMeasureNavigation;
    private final Runnable mUpdateNavigation = () -> refreshNavigation(getSelectedHeaderId());
    private final FragmentManager.FragmentLifecycleCallbacks mContentLifecycle =
            new FragmentManager.FragmentLifecycleCallbacks() {
                @Override
                public void onFragmentViewCreated(@NonNull FragmentManager fm, @NonNull Fragment fragment,
                                                  @NonNull View view, Bundle state) {
                    if (fragment == getMainFragment()) {
                        int section = getSelectedHeaderId();
                        configureContentGrid(view, usesHomeGridTop(section));
                        if (BuildConfig.DEBUG) {
                            Log.d(NAV_TAG, "attached page id=" + getSelectedHeaderId()
                                    + " fragment=" + fragment.getClass().getSimpleName());
                        }
                        view.post(() -> {
                            if (fragment != getMainFragment()) return;
                            focusOnContentIfNeeded();
                            enterPendingContent();
                        });
                    }
                }
            };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(null);

        if (getContext() == null) {
            return;
        }
        
        mCrashRestorer = new CrashRestorer(getContext(), savedInstanceState);
        mIsFragmentCreated = true;

        mSections = new HashMap<>();
        mHandler = new Handler();
        long presenterStart = EdifyStartup.now();
        mBrowsePresenter = BrowsePresenter.instance(getContext());
        EdifyStartup.end("browse_presenter", presenterStart);
        mBrowsePresenter.setView(this);
        mProgressBarManager = new ProgressBarManager();

        setupAdapter();
        setupFragmentFactory();
        mHorizontalBrowse = "org.smarttube.beta".equals(getContext().getPackageName());
        mSearchOpen = mHorizontalBrowse && savedInstanceState != null && savedInstanceState.getBoolean(SEARCH_TAG);
        setupUi();

        enableMainFragmentScaling(false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putBoolean(SEARCH_TAG, mSearchOpen);
        // Called when the activity is paused
        mCrashRestorer.persistHeaderIndex(outState, getSelectedPosition());
        mCrashRestorer.persistVideo(outState, mBrowsePresenter.getCurrentVideo());
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        long inflate = EdifyStartup.now();
        View root = super.onCreateView(inflater, container, savedInstanceState);
        EdifyStartup.end("leanback_inflate", inflate);

        mProgressBarManager.setRootView((ViewGroup) root);
        if (mHorizontalBrowse) {
            root.setBackground(new EdifyBrowseGradient(root.getContext()));
            installHorizontalNavigation(inflater, root);
        }

        return root;
    }

    private void installHorizontalNavigation(LayoutInflater inflater, View root) {
        EdifyStartup.mark("navigation_start");
        BrowseFrameLayout frame = root.findViewById(R.id.browse_frame);
        View dock = frame.findViewById(R.id.browse_container_dock);
        mBrowseDock = dock;
        mSearchDock = new FrameLayout(requireContext());
        mSearchDock.setId(R.id.edify_search_dock);
        mSearchDock.setClipChildren(false); mSearchDock.setClipToPadding(false);
        mSearchDock.setVisibility(mSearchOpen ? View.VISIBLE : View.GONE);
        if (mSearchOpen) mBrowseDock.setVisibility(View.INVISIBLE);
        frame.addView(mSearchDock, new FrameLayout.LayoutParams(-1, -1));
        frame.findViewById(R.id.browse_headers_dock).setVisibility(View.GONE);
        NavigateTitleView title = (NavigateTitleView) getTitleView();
        mHeaderProfile = title.takeProfileForEdifyHeader();
        mHeaderSettings = new EdifySettingsOrb(requireContext());
        mHeaderSettings.setOnOrbClickedListener(v -> activateNavigation(MediaGroup.TYPE_SETTINGS));
        mHeaderSettings.setOnFocusChangeListener((v, focused) -> {
            if (focused) onNavigationTabFocused(MediaGroup.TYPE_SETTINGS);
        });
        mNowPlaying = new EdifyNowPlayingButton(requireContext());
        mNowPlaying.setBeforeOpen(() -> {
            mOpeningYouTubeFromTikTok = isTikTokOpen();
            if (mTikToks != null) mTikToks.suspend();
            SearchTagsFragment search = mSearchOpen ? integratedSearch() : null;
            if (search != null) search.rememberPlaybackReturn();
        });
        View strip = inflater.inflate(R.layout.edify_horizontal_navigation, frame, false);
        EdifyHeaderBand band = new EdifyHeaderBand(requireContext(), strip, mNowPlaying, mHeaderSettings, mHeaderProfile);
        band.setId(R.id.edify_header_band);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        params.topMargin = getResources().getDimensionPixelSize(R.dimen.edify_navigation_header_gap);
        frame.addView(band, params);
        mNavigation = new EdifyHorizontalNavigation(inflater, strip, this);
        View playlistSlot = mNavigation.buttonFor(MediaGroup.TYPE_USER_PLAYLISTS);
        playlistSlot.setId(View.generateViewId());
        mHeaderProfile.setOnKeyListener((v, key, event) -> handleHeaderSideKey(v, key, event));
        mHeaderSettings.setOnKeyListener((v, key, event) -> handleHeaderSideKey(v, key, event));
        mNowPlaying.setOnKeyListener((v, key, event) -> handleHeaderSideKey(v, key, event));

        mMeasureNavigation = () -> {
            int contentGap = getResources().getDimensionPixelSize(contentGapResource(getSelectedHeaderId()));
            setTopMargin(dock, band.getBottom() + contentGap);
            if (mTikToks != null) {
                setTopMargin(mTikToks, mTikToks.isImmersivePlayer() ? 0 : band.getBottom());
                mTikToks.setHeaderInset(band.getBottom());
            }
            setTopMargin(mSearchDock, band.getBottom() + getResources()
                    .getDimensionPixelSize(R.dimen.edify_integrated_search_gap));
        };
        frame.getViewTreeObserver().addOnGlobalLayoutListener(mMeasureNavigation);
        frame.setOnFocusSearchListener((focused, direction) -> {
            if (direction == View.FOCUS_UP && (dock.hasFocus() || mSearchDock.hasFocus())) return activeNavigationTab();
            return null;
        });
        mHeaderPlayback = PlaybackPresenter.instance(requireContext());
        mHeaderPlayback.addBackgroundHeaderListener(mHeaderPlaybackChanged);
        refreshNavigation(getSelectedHeaderId());
        EdifyStartup.mark("navigation_constructed");
        getChildFragmentManager().registerFragmentLifecycleCallbacks(mContentLifecycle, false);
    }

    private boolean handleHeaderSideKey(View control, int key, KeyEvent event) {
        boolean horizontal = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (!horizontal && key != KeyEvent.KEYCODE_DPAD_UP && key != KeyEvent.KEYCODE_DPAD_DOWN) return false;
        if (event.getAction() != KeyEvent.ACTION_DOWN || mNavigation == null) return true;
        if (key == KeyEvent.KEYCODE_DPAD_DOWN && event.getRepeatCount() == 0) {
            enterActiveNavigation();
        } else if (horizontal) {
            boolean right = key == KeyEvent.KEYCODE_DPAD_RIGHT;
            View next = null;
            if (control == mHeaderProfile && !right) next = mHeaderSettings;
            if (control == mHeaderSettings) next = right ? mHeaderProfile : mNavigation.physicalEdge(true);
            if (control == mNowPlaying && right) next = mNavigation.physicalEdge(false);
            if (next != null) next.requestFocus();
        }
        return true;
    }

    @Override
    public void focusHeaderEdge(boolean right) {
        View target = right ? mHeaderSettings : mNowPlaying;
        if (target != null && target.isShown()) target.requestFocus();
    }

    static int contentGapResource(int section) {
        if (section == MediaGroup.TYPE_USER_PLAYLISTS) return R.dimen.edify_playlist_dock_gap;
        if (section == MediaGroup.TYPE_SETTINGS) return R.dimen.edify_settings_dock_gap;
        return R.dimen.edify_navigation_content_gap;
    }

    static boolean usesHomeGridTop(int section) {
        return section == MediaGroup.TYPE_SETTINGS;
    }

    private static void configureContentGrid(View view, boolean compactTop) {
        if (view instanceof VerticalGridView) {
            ((VerticalGridView) view).setFocusOutFront(true);
            if (compactTop) ((VerticalGridView) view).setWindowAlignment(VerticalGridView.WINDOW_ALIGN_BOTH_EDGE);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) configureContentGrid(group.getChildAt(i), compactTop);
        }
    }

    boolean focusNavigationOnBack() {
        if (isTikTokOpen()) return mTikToks.onBack();
        if (mSearchOpen) {
            SearchTagsFragment search = integratedSearch();
            return search != null && search.hideIntegratedKeyboard() || closeIntegratedSearch();
        }
        if (getMainFragment() instanceof LocalLikesFragment
                && ((LocalLikesFragment) getMainFragment()).cancelReorder()) return true;
        if (getMainFragment() instanceof LocalPlaylistsFragment) {
            LocalPlaylistsFragment playlists = (LocalPlaylistsFragment) getMainFragment();
            if (playlists.exitModify() || playlists.closePlaylist()) return true;
        }
        View tab = activeNavigationTab();
        if (tab == null || !(hasFocus() || getTitleView() != null && getTitleView().hasFocus())) return false;
        mPendingEntry = -1;
        return tab.requestFocus();
    }

    private static void setTopMargin(View view, int margin) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        if (params.topMargin != margin) {
            params.topMargin = margin;
            view.setLayoutParams(params);
        }
    }

    @Override
    protected boolean hasPersistentBrowseTitle() {
        return mHorizontalBrowse;
    }

    @Override
    protected int getMainFragmentAlignmentOffset() {
        return mHorizontalBrowse ? 0 : super.getMainFragmentAlignmentOffset();
    }

    public View activeNavigationTab() {
        if (mNavigation == null) return null;
        if (isTikTokOpen()) return mNavigation.buttonFor(MediaGroup.TYPE_USER_PLAYLISTS);
        if (mSearchOpen) return mNavigation.buttonFor(EdifyHorizontalNavigation.SEARCH);
        int id = getSelectedHeaderId();
        if (id == MediaGroup.TYPE_SETTINGS) return mHeaderSettings;
        return mNavigation.buttonFor(id < 0 ? MediaGroup.TYPE_HOME : id);
    }

    @Override
    public void enterActiveNavigation() {
        if (isTikTokOpen()) {
            mTikToks.enter();
            return;
        }
        if (mSearchOpen) {
            SearchTagsFragment search = integratedSearch();
            if (search != null) search.focusOnSearchField();
            return;
        }
        int active = getSelectedHeaderId();
        if (EdifyHorizontalNavigation.canEnter(active)) {
            mPendingEntry = active;
            enterPendingContent();
        }
    }

    @Override
    public void activateNavigation(int section) {
        mPendingEntry = -1;
        if (section == MediaGroup.TYPE_USER_PLAYLISTS && mNavigation != null
                && TikTokDestination.replacesPlaylists(requireContext())) {
            openTikToks();
            return;
        }
        closeTikToks();
        if (section != MediaGroup.TYPE_USER_PLAYLISTS && getMainFragment() instanceof LocalPlaylistsFragment) {
            ((LocalPlaylistsFragment) getMainFragment()).leaveCatalog();
        }
        if (section == EdifyHorizontalNavigation.SEARCH) {
            openIntegratedSearch();
        } else {
            closeIntegratedSearch();
            openNavigationSection(section, false);
        }
    }

    boolean handleImmersiveTikTokKey(KeyEvent event) {
        if (!isTikTokOpen()) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN && isResumed() && requireView().findFocus() != null) {
            mTikTokResumeFocus.cancel();
        }
        return mTikToks.handleImmersiveKey(event);
    }

    private boolean isTikTokOpen() {
        return mTikToks != null && mTikToks.getVisibility() == View.VISIBLE;
    }

    private void ensureTikTokDestination() {
        if (mTikToks != null) return;
        BrowseFrameLayout frame = requireView().findViewById(R.id.browse_frame);
        EdifyHeaderBand band = frame.findViewById(R.id.edify_header_band);
        mTikToks = new TikTokDestination(requireContext(), () -> {
            if (mHeaderPlayback != null && mHeaderPlayback.getView() != null) {
                mHeaderPlayback.getView().setPlayWhenReady(false);
            }
        }, this::focusActiveNavigationTab);
        frame.addView(mTikToks, frame.indexOfChild(band), new FrameLayout.LayoutParams(-1, -1));
        mTikToks.setHeaderOverlay(band);
        mTikTokFocusPreDraw = () -> {
            if (isTikTokOpen()) mTikTokResumeFocus.restore(isResumed(), frame.hasWindowFocus(), activeNavigationTab(), mTikToks);
            return true;
        };
        mTikTokWindowFocus = focused -> {
            if (focused && isTikTokOpen()) frame.invalidate();
        };
        frame.getViewTreeObserver().addOnPreDrawListener(mTikTokFocusPreDraw);
        frame.getViewTreeObserver().addOnWindowFocusChangeListener(mTikTokWindowFocus);
        mTikToks.setTabId(mNavigation.buttonFor(MediaGroup.TYPE_USER_PLAYLISTS).getId());
        mMeasureNavigation.onGlobalLayout();
    }

    private void openTikToks() {
        ensureTikTokDestination();
        closeIntegratedSearch();
        if (getMainFragment() instanceof LocalPlaylistsFragment) {
            ((LocalPlaylistsFragment) getMainFragment()).leaveCatalog();
        }
        mBrowseDock.setVisibility(View.INVISIBLE);
        mTikToks.show();
        refreshNavigation(getSelectedHeaderId());
        focusActiveNavigationTab();
    }

    private void closeTikToks() {
        mTikTokResumeFocus.cancel();
        if (!isTikTokOpen()) return;
        mTikToks.hide();
        mBrowseDock.setVisibility(mSearchOpen ? View.INVISIBLE : View.VISIBLE);
        refreshNavigation(getSelectedHeaderId());
    }

    public boolean openIntegratedSearch() {
        if (mSearchDock == null || getChildFragmentManager().isStateSaved()) return false;
        closeTikToks();
        if (!mSearchOpen) {
            if (getMainFragment() instanceof LocalPlaylistsFragment) {
                ((LocalPlaylistsFragment) getMainFragment()).leaveCatalog();
            }
            mSearchOpen = true;
            mPendingEntry = -1;
            mBrowseDock.setVisibility(View.INVISIBLE);
            mSearchDock.setVisibility(View.VISIBLE);
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.edify_search_dock, new SearchTagsFragment(), SEARCH_TAG).commitNow();
            refreshNavigation(getSelectedHeaderId());
        }
        focusActiveNavigationTab();
        return true;
    }

    private SearchTagsFragment integratedSearch() {
        return (SearchTagsFragment) getChildFragmentManager().findFragmentByTag(SEARCH_TAG);
    }

    public boolean closeIntegratedSearch() {
        if (!mSearchOpen || getChildFragmentManager().isStateSaved()) return false;
        SearchTagsFragment search = integratedSearch();
        mSearchOpen = false;
        if (search != null) {
            search.hideIntegratedKeyboard();
            search.onFinish();
            getChildFragmentManager().beginTransaction().remove(search).commitNow();
        }
        mSearchDock.setVisibility(View.GONE);
        mBrowseDock.setVisibility(View.VISIBLE);
        refreshNavigation(getSelectedHeaderId());
        focusActiveNavigationTab();
        return true;
    }

    @Override
    public void focusAboveTabs() {
        mPendingEntry = -1;
        if (mNavigation == null) focusTitleActions();
    }

    public void focusTitleActions() {
        if (mHeaderProfile != null && mHeaderProfile.isShown()) {
            mHeaderProfile.requestFocus();
            return;
        }
        View title = getTitleView();
        if (title != null) title.requestFocus();
    }

    @Override
    public boolean openHorizontalTabMenu(int tab) {
        if (mNavigation == null) return false;
        return SectionControls.show(mNavigation, tab, mSections.get(tab), this::runSlotAction, () -> {
            mRestoreTabFocus = tab;
            restoreNavigationFocus();
        });
    }

    void runSlotAction(SectionControls.SlotAction action) {
        if (action == SectionControls.SlotAction.SHARE) {
            ensureTikTokDestination();
            mTikToks.shareSetup();
        } else if (action == SectionControls.SlotAction.INBOX) {
            openTikToks();
            mTikToks.showInbox(true);
        } else {
            TikTokDestination.replacePlaylists(requireContext(), action == SectionControls.SlotAction.TIKTOK);
            mNavigation.refreshPlaylistSlot();
            activateNavigation(MediaGroup.TYPE_USER_PLAYLISTS);
        }
    }

    private void restoreNavigationFocus() {
        if (mNavigation == null || mRestoreTabFocus == null || !isResumed()) return;
        Integer section = mRestoreTabFocus;
        View tab = mNavigation.buttonFor(section);
        tab.post(() -> {
            if (section.equals(mRestoreTabFocus) && isResumed() && tab.isShown()) {
                mRestoreTabFocus = null;
                tab.requestFocus();
            }
        });
    }

    private void openNavigationSection(int section, boolean enter) {
        mPendingEntry = enter ? section : -1;
        if (getSelectedHeaderId() == section) {
            enterPendingContent();
        } else if (mSections.containsKey(section)) {
            selectSection(indexOf(section), false);
        } else {
            mBrowsePresenter.selectSection(section, enter);
        }
    }

    public boolean focusActiveNavigationTab() {
        View tab = activeNavigationTab();
        return tab != null && tab.requestFocus();
    }

    private void refreshNavigation(int section) {
        int atmosphere = isTikTokOpen() ? EdifySectionAtmosphere.TIKTOK
                : mSearchOpen ? EdifySectionAtmosphere.SEARCH : EdifySectionAtmosphere.NORMAL;
        if (mAtmosphere == null && atmosphere != EdifySectionAtmosphere.NORMAL && mBrowseDock != null) {
            // Keep normal cold startup free of section-specific decorative initialization.
            mAtmosphere = new EdifySectionAtmosphere(requireContext());
            ((FrameLayout) mBrowseDock.getParent()).addView(mAtmosphere, 0, new FrameLayout.LayoutParams(-1, -1));
            mAtmosphere.setResumed(isResumed());
        }
        if (mAtmosphere != null) mAtmosphere.select(atmosphere);
        if (mNavigation != null) mNavigation.update(isTikTokOpen() ? MediaGroup.TYPE_USER_PLAYLISTS
                : mSearchOpen ? EdifyHorizontalNavigation.SEARCH : section);
        if (mHeaderSettings != null) mHeaderSettings.setSelected(!isTikTokOpen() && !mSearchOpen
                && section == MediaGroup.TYPE_SETTINGS);
        if (mMeasureNavigation != null) mMeasureNavigation.onGlobalLayout();
    }

    private void scheduleNavigationUpdate() {
        if (mNavigation == null) return;
        mHandler.removeCallbacks(mUpdateNavigation);
        mHandler.post(mUpdateNavigation);
    }

    @Override
    public void onNavigationTabFocused(int section) {
        if (section != mPendingEntry) mPendingEntry = -1;
    }

    private void enterPendingContent() {
        if (mPendingEntry < 0 || mPendingEntry != getSelectedHeaderId()) return;
        Fragment fragment = getMainFragment();
        if (fragment == null || fragment.getView() == null
                || fragment != mSectionFragmentFactory.getCurrentFragment()
                && !(fragment instanceof ErrorDialogFragment)) return;
        if (fragment instanceof LocalLikesFragment) {
            ((LocalLikesFragment) fragment).requestFirstSongFocus();
            mPendingEntry = -1;
        } else if (fragment instanceof LocalPlaylistsFragment) {
            if (((LocalPlaylistsFragment) fragment).requestContentFocus()) mPendingEntry = -1;
        } else if (fragment.getView().requestFocus()) {
            mPendingEntry = -1;
        }
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        setupEventListeners();
        if (mHorizontalBrowse && getMainFragment() != null && getMainFragment().getView() != null) {
            configureContentGrid(getMainFragment().getView(), usesHomeGridTop(getSelectedHeaderId()));
        }

        // The horizontal header must be usable before the first remote row arrives.
        if (!mHorizontalBrowse) prepareEntranceTransition();

        mBrowsePresenter.onViewInitialized();

        // Restore state after crash
        mCrashRestorer.restoreHeader((idx, video) -> {
            selectSection(idx, true);
            selectSectionItem(video);
        });
        mCrashRestorer.restorePlayback();
    }

    @Override
    public HeadersSupportFragment onCreateHeadersSupportFragment() {
        return new ExtendedHeadersSupportFragment();
    }

    private void setupEventListeners() {
        getHeadersSupportFragment().setOnHeaderClickedListener(
                (viewHolder, row) -> {
                    long headerId = row.getHeaderItem().getId();
                    int newPosition = indexOf(headerId);

                    if (getHeadersSupportFragment().getSelectedPosition() != newPosition) {
                        // touch screen support
                        getHeadersSupportFragment().setSelectedPosition(newPosition);
                    } else {
                        // update section when clicked or pressed
                        mBrowsePresenter.onSectionFocused((int) headerId);
                        startHeadersTransitionSafe(false);
                    }
                }
        );

        ((ExtendedHeadersSupportFragment) getHeadersSupportFragment()).setOnHeaderLongPressedListener(
                (viewHolder, row) -> {
                    long headerId = row.getHeaderItem().getId();

                    mBrowsePresenter.onSectionLongPressed((int) headerId);
                }
        );

        ((ExtendedHeadersSupportFragment) getHeadersSupportFragment()).setOnHeaderNavigationListener((view, key, event) -> {
            int direction = view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                    ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
            if (event.getAction() != KeyEvent.ACTION_DOWN || key != direction || !isShowingHeaders()
                    || getSelectedHeaderId() != BrowseSection.ID_LOCAL_LIKES
                    || !(getMainFragment() instanceof LocalLikesFragment)) return false;
            LocalLikesFragment library = (LocalLikesFragment) getMainFragment();
            library.requestFirstSongFocus();
            startHeadersTransitionSafe(false);
            return true;
        });

        if (!mHorizontalBrowse) {
            setOnSearchClickedListener(view -> SearchPresenter.instance(getContext()).startSearch(null));
        }
    }

    private void setupFragmentFactory() {
        mSectionFragmentFactory = new BrowseSectionFragmentFactory(
                (row) -> {
                    if (!mHorizontalBrowse) focusOnContentIfNeeded();
                    int section = (int) row.getHeaderItem().getId();
                    refreshNavigation(section);
                    if (mHorizontalBrowse && BuildConfig.DEBUG) Log.d(NAV_TAG, "select page id=" + section);
                    mBrowsePresenter.onSectionFocused(section);
                }
        );

        getMainFragmentRegistry().registerFragment(PageRow.class, mSectionFragmentFactory);
    }

    private int indexOf(long headerId) {
        for (int i = 0; i < mSectionRowAdapter.size(); i++) {
            PageRow row = (PageRow) mSectionRowAdapter.get(i);
            HeaderItem header = row.getHeaderItem();
            if (header.getId() == headerId) {
                return i;
            }
        }

        return 0;
    }

    private void setupAdapter() {
        // Map category results from the database to ListRow objects.
        // This Adapter is used to render the MainFragment sidebar labels.
        mSectionRowAdapter = new ArrayObjectAdapter(new ListRowPresenter());
        setAdapter(mSectionRowAdapter);
    }

    private void setupUi() {
        if (getContext() == null) {
            return;
        }

        // This Leanback fork only resolves selected PageRows when header machinery is enabled.
        setHeadersState(mHorizontalBrowse ? HEADERS_HIDDEN : HEADERS_ENABLED);
        setHeadersTransitionOnBackEnabled(!mHorizontalBrowse);

        int brandColorRes = Helpers.getThemeAttr(getContext(), R.attr.brandColor);
        int brandAccentColorRes = Helpers.getThemeAttr(getContext(), R.attr.brandAccentColor);

        updateBadge();

        // This title replaces badge in case one is null
        //setTitle(getString(R.string.browse_title));

        // Set fastLane (or headers) background color
        setBrandColor(ContextCompat.getColor(getContext(), brandColorRes));

        // Set search icon color.
        setSearchAffordanceColor(ContextCompat.getColor(getContext(), brandAccentColorRes));

        setHeaderPresenterSelector(new PresenterSelector() {
            private final Map<Integer, Presenter> mPresenterMap = new HashMap<>();

            @Override
            public Presenter getPresenter(Object o) {
                Presenter presenter = mPresenterMap.get(o.hashCode());

                if (presenter == null) {
                    presenter = new IconHeaderItemPresenter(getHeaderResId(o), getIconUrl(o));
                    mPresenterMap.put(o.hashCode(), presenter);
                }

                return presenter;
            }

            private int getHeaderResId(Object o) {
                if (o instanceof PageRow) {
                    return ((SectionHeaderItem) ((PageRow) o).getHeaderItem()).getResId();
                }

                return -1;
            }

            private String getIconUrl(Object o) {
                if (o instanceof PageRow) {
                    return ((SectionHeaderItem) ((PageRow) o).getHeaderItem()).getIconUrl();
                }

                return null;
            }
        });
    }

    private int getSelectedHeaderId() {
        if (getSelectedPosition() < 0 || getSelectedPosition() >= mSectionRowAdapter.size()) {
            return -1;
        }

        return (int) ((PageRow) mSectionRowAdapter.get(getSelectedPosition())).getHeaderItem().getId();
    }
    
    public void updateErrorIfEmpty(ErrorFragmentData data) {
        mHandler.postDelayed(() -> showErrorIfEmpty(data), 500); // need delay because header may be not updated
    }

    @Override
    public void showError(ErrorFragmentData data) {
        replaceMainFragment(new ErrorDialogFragment(data));
    }

    private void showErrorIfEmpty(ErrorFragmentData data) {
        if (isEmpty()) {
            replaceMainFragment(new ErrorDialogFragment(data));
        }
    }

    private void replaceMainFragment(Fragment fragment) {
        //Object mainFragment = Helpers.getField(this,"mMainFragment");
        Fragment mainFragment = getMainFragment();

        if (mainFragment != null && fragment != null && mainFragment != fragment) {
            Helpers.setField(this, "mMainFragment", fragment);

            FragmentTransaction ft = getChildFragmentManager().beginTransaction();
            ft.replace(R.id.scale_frame, fragment);
            //mFocusOnContent = !isShowingHeaders(); // Fix focus lost when error fragment shown and sidebar is hidden
            mFocusOnContent = hasFocus(); // Maintain focus
            ft.runOnCommit(this::focusOnContentIfNeeded);
            ft.commitAllowingStateLoss(); // FIX: "Can not perform this action after onSaveInstanceState"
        }
    }

    @Override
    public void addSection(int index, BrowseSection section) {
        if (section == null) {
            return;
        }

        if (mSections.get(section.getId()) != null && (index == -1 || indexOf(section.getId()) == index)) {
            return;
        }

        removeSection(section);

        mSections.put(section.getId(), section);
        createHeader(index, section);
        scheduleNavigationUpdate();
    }

    @Override
    public void removeSection(BrowseSection section) {
        if (section == null) {
            return;
        }

        mSections.remove(section.getId());
        removeHeader(section);
        scheduleNavigationUpdate();
    }

    @Override
    public void removeAllSections() {
        mSections.clear();
        mSectionRowAdapter.clear();
        scheduleNavigationUpdate();
    }

    @Override
    public void updateSection(VideoGroup group) {
        restoreMainFragment();

        mSectionFragmentFactory.updateCurrentFragment(group);

        enterPendingContent();
        fixInvisibleSearchOrb();
    }

    @Override
    public void refreshPlaylistLibrary(boolean force) {
        if (mSectionFragmentFactory.getCurrentFragment() instanceof LocalPlaylistsFragment) {
            ((LocalPlaylistsFragment) mSectionFragmentFactory.getCurrentFragment()).refreshMode(force);
        }
    }

    @Override
    public void updateSection(SettingsGroup group) {
        restoreMainFragment();

        mSectionFragmentFactory.updateCurrentFragment(group);
        enterPendingContent();
    }

    @Override
    public void selectSection(int index, boolean focusOnContent) {
        if (index >= 0 && mSectionRowAdapter.size() > 0) {
            mFocusOnContent = focusOnContent; // focus after header transition

            // Fix refresh current section
            if (getSelectedPosition() == index) {
                // update section manually
                // headers transition event not fired on the same index
                focusOnContentIfNeeded();
                mBrowsePresenter.onSectionFocused(getSelectedHeaderId());
            }

            // Need select again if current header is removed previously (can't check for it right now)
            // Fallback to the last section if index above size
            setSelectedPosition(index < mSectionRowAdapter.size() ? index : mSectionRowAdapter.size() - 1, false);
            scheduleNavigationUpdate();
        }
    }

    @Override
    public void focusOnContent() {
        if (mPendingEntry >= 0) {
            enterPendingContent();
            return;
        }
        startHeadersTransitionSafe(false);
        if (getMainFragment() instanceof LocalPlaylistsFragment) {
            ((LocalPlaylistsFragment) getMainFragment()).requestContentFocus();
        } else if (getMainFragment() != null && getMainFragment().getView() != null) {
            getMainFragment().getView().requestFocus();
        }
    }

    /**
     * Usually called after header transition or fragment transaction
     */
    private void focusOnContentIfNeeded() {
        if (mFocusOnContent) {
            focusOnContent();
            mFocusOnContent = false;
        }
    }

    private boolean hasFocus() {
        if (getMainFragment() == null || getMainFragment().getView() == null) {
            return false;
        }

        return getMainFragment().getView().hasFocus();
    }

    @Override
    public void selectSectionItem(int index) {
        if (index >= 0) {
            mSectionFragmentFactory.setCurrentFragmentItemIndex(index);
        }
    }

    @Override
    public void selectSectionItem(Video item) {
        if (item != null) {
            mSectionFragmentFactory.selectCurrentFragmentItem(item);
        }
    }

    /**
     * Fix: IllegalStateException: "Can not perform this action after onSaveInstanceState"
     */
    private void startHeadersTransitionSafe(boolean withHeaders) {
        // Fix: IllegalStateException: "Can not perform this action after onSaveInstanceState"
        if (mHorizontalBrowse || !Utils.checkActivity(getActivity())) {
            return;
        }

        try {
            startHeadersTransition(withHeaders);
        } catch (IllegalStateException e) {
            // NOP
        }
    }

    /**
     * Restore after the error fragment
     */
    private void restoreMainFragment() {
        Fragment currentFragment = mSectionFragmentFactory.getCurrentFragment();

        if (currentFragment != null) {
            replaceMainFragment(currentFragment);
        }
    }

    private void createHeader(int index, BrowseSection header) {
        HeaderItem headerItem = new SectionHeaderItem(header);

        PageRow pageRow = new PageRow(headerItem);
        if (index == -1 || mSectionRowAdapter.size() < index) {
            mSectionRowAdapter.add(pageRow); // add to the end
        } else {
            mSectionRowAdapter.add(index, pageRow);
        }
    }

    private void removeHeader(BrowseSection header) {
        Object foundHeader = null;

        for (Object item : mSectionRowAdapter.unmodifiableList()) {
            if (((PageRow) item).getHeaderItem().getId() == header.getId()) {
                foundHeader = item;
                break;
            }
        }

        if (foundHeader != null) {
            mSectionRowAdapter.remove(foundHeader);
        }
    }

    @Override
    public void clearSection(BrowseSection section) {
        mSectionFragmentFactory.clearCurrentFragment();
    }

    @Override
    public void onDestroyView() {
        if (mAtmosphere != null) mAtmosphere.close();
        mAtmosphere = null;
        mTikTokResumeFocus.cancel();
        mSectionFragmentFactory.cleanup();
        if (mNavigation != null) {
            if (mHeaderPlayback != null) mHeaderPlayback.removeBackgroundHeaderListener(mHeaderPlaybackChanged);
            mHandler.removeCallbacks(mRefreshNowPlaying);
            if (mNowPlaying != null) mNowPlaying.clear();
            mNowPlaying = null;
            mHeaderPlayback = null;
            mHeaderProfile = null;
            mHeaderSettings = null;
            View frame = requireView().findViewById(R.id.browse_frame);
            frame.getViewTreeObserver().removeOnGlobalLayoutListener(mMeasureNavigation);
            if (mTikTokFocusPreDraw != null) {
                frame.getViewTreeObserver().removeOnPreDrawListener(mTikTokFocusPreDraw);
                frame.getViewTreeObserver().removeOnWindowFocusChangeListener(mTikTokWindowFocus);
            }
            mTikTokFocusPreDraw = null;
            mTikTokWindowFocus = null;
            mMeasureNavigation = null;
            getChildFragmentManager().unregisterFragmentLifecycleCallbacks(mContentLifecycle);
            mHandler.removeCallbacks(mUpdateNavigation);
            mNavigation = null;
            mPendingEntry = -1;
        }

        if (mTikToks != null) mTikToks.hide();
        mTikToks = null;
        mSearchDock = null;
        mBrowseDock = null;
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mBrowsePresenter.onViewDestroyed();
    }

    @Override
    public void onPause() {
        if (mOpeningYouTubeFromTikTok && isTikTokOpen()) {
            mRestoreTabFocus = null;
            mTikTokResumeFocus.arm(true);
        }
        if (mAtmosphere != null) mAtmosphere.setResumed(false);
        if (mTikToks != null) mTikToks.suspend();
        super.onPause();

        if (!mIsFragmentCreated) {
            mBrowsePresenter.onViewPaused();
        }
    }

    @Override
    public void onStop() {
        if (isTikTokOpen() && !mOpeningYouTubeFromTikTok) {
            mRestoreTabFocus = null;
            mTikTokResumeFocus.arm(false);
        }
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        mOpeningYouTubeFromTikTok = false;
        if (mAtmosphere != null) mAtmosphere.setResumed(true);

        if (!mIsFragmentCreated) {
            mBrowsePresenter.onViewResumed();
        }

        mIsFragmentCreated = false;
        mRefreshNowPlaying.run();
        restoreNavigationFocus();
        if (mNavigation != null) mNavigation.reloadOrder();
        SectionControls.SlotAction slotAction = EdifyForegroundHeader.takeSlotAction();
        if (slotAction != null) runSlotAction(slotAction);
        Integer destination = EdifyForegroundHeader.takeDestination();
        if (destination != null) activateNavigation(destination);
        if (isTikTokOpen()) {
            mTikToks.revealNativeControls();
            requireView().invalidate();
        }
    }

    /**
     * Fix suddenly invisible search orb<br/>
     * Could happen on topmost category when the page partially scrolled<br/>
     * More info: {@link TitleHelper}
     */
    private void fixInvisibleSearchOrb() {
        if (!mHorizontalBrowse && isShowingTitle() && getTitleView() != null && getTitleView().getVisibility() != View.VISIBLE) {
            getTitleView().setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void showProgressBar(boolean show) {
        Runnable callback;

        if (show) {
            callback = mProgressBarManager::show;
        } else {
            callback = mProgressBarManager::hide;
        }

        // Essential. Need to run on the main thread.
        new Handler(Looper.getMainLooper()).post(callback);
    }

    @Override
    public boolean isProgressBarShowing() {
        return mProgressBarManager.isShowing();
    }

    @Override
    public boolean isEmpty() {
        return mSectionFragmentFactory == null || mSectionFragmentFactory.isEmpty();
    }

    @Override
    public void updateBadge() {
        if (getContext() == null) {
            return;
        }

        SplashPresenter splashPresenter = SplashPresenter.instance(getContext());

        if (splashPresenter == null) {
            return;
        }

        int appLogoRes = Helpers.getThemeAttr(getContext(), R.attr.appLogo);

        Drawable bridgeIcon = Utils.getDrawable(getContext(), splashPresenter.getBridgePackageName(), "app_icon");

        // Top right corner logo
        setBadgeDrawable(bridgeIcon != null ? bridgeIcon : appLogoRes > 0 ? ContextCompat.getDrawable(getContext(), appLogoRes) : null);
    }
}
