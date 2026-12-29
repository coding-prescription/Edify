package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.os.Bundle;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyBrowseGradient;
import android.os.Handler;
import android.os.Looper;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.RelativeLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.Presenter;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.MediaServiceSearchTagProvider;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseFragment;
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer;
import com.liskovsoft.smartyoutubetv2.common.prefs.SearchData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.search.tags.vineyard.SearchTagsFragmentBase;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

public class SearchTagsFragment extends SearchTagsFragmentBase {
    private SearchActivation mActivation;
    private android.view.ViewTreeObserver.OnGlobalFocusChangeListener mTerminalFocus;

    private static final String TAG = SearchTagsFragment.class.getSimpleName();
    private SearchPresenter mSearchPresenter;
    private boolean mIntegrated;
    private boolean mInitializing;
    private Map<Integer, VideoGroupObjectAdapter> mSearchGroupAdapters;
    private String mSearchQuery;
    private String mNewQuery;
    private VideoCardPresenter mCardPresenter;
    private ShortsCardPresenter mShortsPresenter;
    private SearchData mSearchData;
    private boolean mIsFragmentCreated;
    private CrashRestorer mCrashRestorer;
    private boolean mCompact;
    private boolean mSearchActive;
    private boolean mRequestRunning;
    private EdifyCompactSearchResults mCompactResults;
    private EdifyRecentSearchShelf mRecentShelf;
    private boolean mShowingRecent;
    private Runnable mPlaybackReturnFocus;
    private long mFocusVisit;

    public void rememberPlaybackReturn() {
        if (!mCompact || mInput == null) return;
        String query = getSearchBarText();
        mPlaybackReturnFocus = () -> {
            if (java.util.Objects.equals(query, getSearchBarText()) && mInput != null) {
                EdifySearchReturnFocus.focusInput(mInput, () -> isResumed() && mInput.isShown());
            }
        };
    }

    private void rememberSearchLaunch(Video video) {
        if (video.hasVideo() && !video.isBadgePlaylistInChannel()) rememberPlaybackReturn();
    }

    private boolean canRestorePlaybackFocus(long visit) {
        View root = getView();
        return visit == mFocusVisit && isResumed() && root != null && root.isShown();
    }
    private EditText mInput;
    private EdifySearchDebounce mDebounce;
    private final Handler mSearchHandler = new Handler(Looper.getMainLooper());
    private TextWatcher mTextWatcher;
    private final Runnable mReadInput = this::readCompactInput;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        mCompact = "org.smarttube.beta".equals(requireContext().getPackageName());
        mIntegrated = getParentFragment() instanceof BrowseFragment;
        if (mCompact) {
            mDebounce = new EdifySearchDebounce(new EdifySearchDebounce.Scheduler() {
                @Override public void schedule(Runnable task, long delay) { mSearchHandler.postDelayed(task, delay); }
                @Override public void cancel(Runnable task) { mSearchHandler.removeCallbacks(task); }
            }, this::requestCompactSearch);
        }
        super.onCreate(null); // Real restore takes place in the presenter

        if (getContext() == null) {
            throw new IllegalStateException("Can't create SearchTagsFragment: the context is null");
        }

        mCrashRestorer = new CrashRestorer(getContext(), savedInstanceState);
        mIsFragmentCreated = true;
        mSearchPresenter = SearchPresenter.instance(getContext());
        mSearchPresenter.setView(this);
        mCardPresenter = new VideoCardPresenter();
        mShortsPresenter = new ShortsCardPresenter();
        mSearchGroupAdapters = new HashMap<>();
        mSearchData = SearchData.instance(getContext());

        setupEventListeners();
        setKeyboardAutoShowEnabled(!mCompact && mSearchData.isKeyboardAutoShowEnabled());
        setKeyboardFixEnabled(mSearchData.isKeyboardFixEnabled());
        setTypingCorrectionDisabled(mSearchData.isTypingCorrectionDisabled());
    }

    @Override
    public boolean hasResults() {
        return mCompact ? mCompactResults != null && !mCompactResults.isEmpty() : super.hasResults();
    }

    @Override
    public boolean usesCompactSearch() {
        return mCompact;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        View root = super.onCreateView(inflater, container, state);
        if (!mCompact) return root;
        if (!mIntegrated) root.setBackground(new EdifyBrowseGradient(root.getContext()));

        View bar = root.findViewById(R.id.lb_search_bar);
        View speech = root.findViewById(R.id.lb_search_bar_speech_orb);
        speech.setVisibility(View.GONE);
        speech.setFocusable(false);
        View items = root.findViewById(R.id.lb_search_bar_items);
        RelativeLayout.LayoutParams itemParams = (RelativeLayout.LayoutParams) items.getLayoutParams();
        itemParams.addRule(RelativeLayout.END_OF, 0);
        itemParams.addRule(RelativeLayout.ALIGN_PARENT_START);
        itemParams.addRule(RelativeLayout.START_OF, R.id.search_settings_orb);
        itemParams.width = ViewGroup.LayoutParams.MATCH_PARENT;
        int fieldMargin = getResources().getDimensionPixelSize(R.dimen.edify_search_input_side_margin);
        itemParams.setMarginStart(fieldMargin);
        itemParams.setMarginEnd(fieldMargin);
        ViewGroup.LayoutParams barParams = bar.getLayoutParams();
        barParams.width = ViewGroup.LayoutParams.MATCH_PARENT;
        bar.setLayoutParams(barParams);
        items.setLayoutParams(itemParams);
        styleSearchControls(bar);

        mInput = root.findViewById(R.id.lb_search_text_editor);
        if (mIntegrated) styleIntegratedInput(root, bar, items, itemParams);
        FrameLayout results = root.findViewById(R.id.lb_results_frame);
        FrameLayout.LayoutParams dock = (FrameLayout.LayoutParams) results.getLayoutParams();
        dock.width = ViewGroup.LayoutParams.MATCH_PARENT;
        results.setLayoutParams(dock);
        int clearance = getResources().getDimensionPixelSize(mIntegrated
                ? R.dimen.edify_integrated_search_results_gap : R.dimen.edify_search_results_clearance);
        bar.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int topMargin = bottom + clearance;
            if (dock.topMargin != topMargin) {
                dock.topMargin = topMargin;
                results.setLayoutParams(dock);
            }
        });
        if (mIntegrated) {
            mActivation = new SearchActivation(items, results);
            items.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (mActivation != null && mInput != null) mActivation.setFocused(mInput.hasFocus());
            });
            ((ViewGroup) root).setClipChildren(false);
            ((ViewGroup) root).setClipToPadding(false);
            ((ViewGroup) bar).setClipChildren(false);
            ((ViewGroup) bar).setClipToPadding(false);
            mTerminalFocus = (oldView, newView) -> {
                mInput.setTextColor(0xff101319);
                mInput.setHintTextColor(0xff555d68);
                mActivation.setFocused(mInput.hasFocus());
            };
            root.getViewTreeObserver().addOnGlobalFocusChangeListener(mTerminalFocus);

        }
        mCompactResults = new EdifyCompactSearchResults(results, mInput, mSearchPresenter,
                (video, position) -> rememberSearchLaunch(video));
        mRecentShelf = new EdifyRecentSearchShelf(results, mInput, mSearchPresenter,
                (video, position) -> rememberSearchLaunch(video));
        mShowingRecent = mInput.getText().toString().trim().isEmpty();
        mRecentShelf.setVisible(mShowingRecent);
        mCompactResults.setVisible(!mShowingRecent);
        mInput.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO) {
                startRecognition();
                return true;
            }
            if (action != EditorInfo.IME_ACTION_SEARCH && action != EditorInfo.IME_ACTION_DONE
                    && !(action == EditorInfo.IME_NULL && event != null
                    && (event.getKeyCode() == KeyEvent.KEYCODE_ENTER || event.getKeyCode() == KeyEvent.KEYCODE_NUMPAD_ENTER))) {
                return false;
            }
            if (event == null || event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                submitQuery(getSearchBarText());
            }
            return true;
        });
        mInput.setOnKeyListener((v, key, event) -> {
            if (mIntegrated && key == KeyEvent.KEYCODE_VOICE_ASSIST) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) startVoiceRecognition();
                return true;
            }
            if (mIntegrated && key == KeyEvent.KEYCODE_DPAD_UP) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && getParentFragment() instanceof BrowseFragment) {
                    ((BrowseFragment) getParentFragment()).focusActiveNavigationTab();
                }
                return true;
            }
            if (key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    submitQuery(getSearchBarText());
                }
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    com.liskovsoft.sharedutils.helpers.Helpers.showKeyboardAlt(v.getContext(), v);
                }
                return true;
            }
            if (key != KeyEvent.KEYCODE_DPAD_DOWN) return false;
            if (mShowingRecent) {
                return event.getAction() == KeyEvent.ACTION_DOWN && mRecentShelf.enter();
            }
            if (mCompactResults.isEmpty()) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) mCompactResults.enter();
            return true;
        });
        mTextWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                mFocusVisit++;
                updateCompactDestination(text.toString());
                mSearchHandler.removeCallbacks(mReadInput);
                mSearchHandler.post(mReadInput);
            }
        };
        mInput.addTextChangedListener(mTextWatcher);
        mSearchActive = true;
        return root;
    }

    private void styleSearchControls(View bar) {
        float zoom = getResources().getFraction(R.fraction.lb_search_orb_focused_zoom, 1, 1);
        int gutter = Math.round(3 * getResources().getDisplayMetrics().density);
        // Leanback scales the whole orb, and integrated Search has a 48dp clipped bar.
        // Keep the surface and the focused shadow within that bar without moving the controls.
        for (int id : new int[]{R.id.search_settings_orb, R.id.lb_search_bar_search_orb}) {
            View orb = bar.findViewById(id);
            orb.findViewById(R.id.search_orb).setBackgroundColor(android.graphics.Color.TRANSPARENT);
            orb.addOnLayoutChangeListener((view, l, t, r, b, oldL, oldT, oldR, oldB) -> {
                int width = r - l;
                int height = b - t;
                int clearance = Math.min(t, bar.getHeight() - b);
                int diameter = searchControlDiameter(width, height, clearance, zoom, gutter);
                int x = (width - diameter) / 2;
                int y = (height - diameter) / 2;
                view.setBackground(new android.graphics.drawable.InsetDrawable(
                        androidx.core.content.ContextCompat.getDrawable(view.getContext(), R.drawable.edify_search_control_glass),
                        x, y, width - diameter - x, height - diameter - y));
                view.setPadding(0, 0, 0, 0);
            });
        }
    }

    static int searchControlDiameter(int width, int height, int clearance, float zoom, int gutter) {
        return Math.max(0, Math.min(Math.min(width, height),
                (int) ((height + 2 * clearance - 2 * gutter) / zoom)));
    }

    private void styleIntegratedInput(View root, View bar, View items, RelativeLayout.LayoutParams field) {
        int height = getResources().getDimensionPixelSize(R.dimen.edify_integrated_search_field_height);
        configurePillBounds((ViewGroup) bar, items, field, height);
        items.setBackground(new SearchPill(getResources()));
        ((ViewGroup) items).setAddStatesFromChildren(true);
        setTitle(getString(R.string.edify_integrated_search_hint));
        android.graphics.drawable.Drawable searchIcon = androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.edify_tab_search).mutate();
        searchIcon.setTint(0xff101319);
        setBadgeDrawable(searchIcon);
        View badge = root.findViewById(R.id.lb_search_bar_badge);
        ViewGroup.MarginLayoutParams iconBounds = (ViewGroup.MarginLayoutParams) badge.getLayoutParams();
        iconBounds.width = iconBounds.height = Math.round(20 * getResources().getDisplayMetrics().density);
        iconBounds.setMarginStart(Math.round(14 * getResources().getDisplayMetrics().density));
        badge.setLayoutParams(iconBounds);
        centerEditor(mInput);
        mInput.setTextColor(0xff101319);
        mInput.setHintTextColor(0xff555d68);
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            android.graphics.drawable.GradientDrawable cursor = new android.graphics.drawable.GradientDrawable();
            cursor.setColor(0xff101319);
            cursor.setSize(Math.max(2, Math.round(2 * getResources().getDisplayMetrics().density)), height / 2);
            mInput.setTextCursorDrawable(cursor);
        }
    }

    static void configurePillBounds(ViewGroup bar, View items, RelativeLayout.LayoutParams field, int height) {
        FrameLayout.LayoutParams barBounds = (FrameLayout.LayoutParams) bar.getLayoutParams();
        barBounds.topMargin = 0;
        float density = bar.getResources().getDisplayMetrics().density;
        barBounds.height = height + 2 * Math.round(10 * density);
        bar.removeView(bar.findViewById(R.id.lb_search_bar_search_orb));
        View settings = bar.findViewById(R.id.search_settings_orb);
        RelativeLayout.LayoutParams control = (RelativeLayout.LayoutParams) settings.getLayoutParams();
        control.removeRule(RelativeLayout.START_OF);
        control.addRule(RelativeLayout.ALIGN_PARENT_END);
        settings.setLayoutParams(control);
        field.removeRule(RelativeLayout.START_OF);
        field.removeRule(RelativeLayout.ALIGN_PARENT_START);
        field.setMarginStart(Math.round(136 * density));
        field.setMarginEnd(Math.round(136 * density));
        bar.setLayoutParams(barBounds);
        field.height = height;
        field.topMargin = 0;
        field.bottomMargin = 0;
        items.setLayoutParams(field);
    }

    static void centerEditor(android.widget.EditText input) {
        float density = input.getResources().getDisplayMetrics().density;
        RelativeLayout.LayoutParams editor = (RelativeLayout.LayoutParams) input.getLayoutParams();
        editor.removeRule(RelativeLayout.END_OF);
        editor.setMarginStart(Math.round(40 * density));
        editor.setMarginEnd(Math.round(40 * density));
        input.setLayoutParams(editor);
        input.setGravity(android.view.Gravity.CENTER);
        input.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        input.setHorizontallyScrolling(true);
    }

    @Override
    public void onStart() {
        super.onStart();
        if (mCompact) {
            getRowsSupportFragment().requireView().setVisibility(View.GONE);
            mSearchActive = true;
            mCompactResults.setActive(true);
        }
    }

    @Override
    public void onPause() {
        if (mActivation != null) mActivation.close();
        mFocusVisit++;
        if (mCompact) {
            mDebounce.cancel();
            mCompactResults.setActive(false);
        }
        super.onPause();
    }

    @Override
    public void onStop() {
        if (mCompact) {
            mSearchActive = false;
            mCompactResults.setActive(false);
            mDebounce.cancel();
            mSearchHandler.removeCallbacks(mReadInput);
            // Keep rendered results and pagination ownership when returning from playback or settings.
            if (mRequestRunning || mSearchPresenter.hasPendingActions()) {
                if (mRequestRunning) mDebounce.invalidateRequest();
                mSearchPresenter.pauseCompactSearch(mRequestRunning);
                mRequestRunning = false;
            }
        }
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        if (mActivation != null) {
            mActivation.close();
            requireView().getViewTreeObserver().removeOnGlobalFocusChangeListener(mTerminalFocus);
            mActivation = null; mTerminalFocus = null;
        }
        mFocusVisit++;
        mPlaybackReturnFocus = null;
        if (mCompact) {
            mSearchActive = false;
            mDebounce.cancel();
            mSearchHandler.removeCallbacksAndMessages(null);
            mSearchPresenter.disposeActions();
            mDebounce.invalidateRequest();
            mInput.removeTextChangedListener(mTextWatcher);
            mTextWatcher = null;
            mInput = null;
            mRecentShelf.close();
            mRecentShelf = null;
            mCompactResults = null;
        }
        super.onDestroyView();
    }

    public boolean hideIntegratedKeyboard() {
        if (mActivation != null) mActivation.setFocused(mInput.hasFocus());
        if (mInput == null || android.os.Build.VERSION.SDK_INT < 30) return false;
        android.view.WindowInsets insets = mInput.getRootWindowInsets();
        android.view.WindowInsetsController controller = mInput.getWindowInsetsController();
        if (insets == null || controller == null || !insets.isVisible(android.view.WindowInsets.Type.ime())) return false;
        controller.hide(android.view.WindowInsets.Type.ime());
        return true;
    }

    private void requestCompactSearch(String query) {
        if (!mSearchActive || mCompactResults == null) {
            mDebounce.invalidateRequest();
            return;
        }
        mSearchPresenter.onSearch(query);
    }

    private void updateCompactDestination(String query) {
        boolean showRecent = query.trim().isEmpty();
        if (showRecent == mShowingRecent) return;
        mShowingRecent = showRecent;
        mRecentShelf.setVisible(showRecent);
        mCompactResults.setVisible(!showRecent);
        if (showRecent) {
            mDebounce.changed("");
            mDebounce.invalidateRequest();
            mSearchPresenter.clearCompactQuery();
            mRequestRunning = false;
            mCompactResults.clear();
        }
    }

    private void readCompactInput() {
        if (!mSearchActive || !isResumed() || mInput == null) return;
        // TV IMEs may leave composing spans on settled text until Enter or keyboard dismissal.
        mDebounce.changed(mInput.getText().toString());
    }

    private void setupEventListeners() {
        ItemViewLongPressedListener listener = new ItemViewLongPressedListener();
        mCardPresenter.setOnItemViewLongPressedListener(listener);
        mShortsPresenter.setOnItemViewLongPressedListener(listener);
        setSearchTagsLongPressListener(listener);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Called when the activity is paused
        mCrashRestorer.persistVideo(outState, mSearchPresenter.getCurrentVideo());
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        mInitializing = true;
        mSearchPresenter.onViewInitialized();
        mInitializing = false;

        if (!mIntegrated) mCrashRestorer.restorePlayback();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mSearchPresenter.onViewDestroyed();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mActivation != null) mActivation.setFocused(mInput.hasFocus());

        if (!mIsFragmentCreated) {
            mSearchPresenter.onViewResumed();
        }

        mIsFragmentCreated = false;
        if (mCompact) {
            mCompactResults.setActive(true);
            readCompactInput();
            mDebounce.schedule();
            Runnable restore = mPlaybackReturnFocus;
            mPlaybackReturnFocus = null;
            if (restore != null) {
                long visit = ++mFocusVisit;
                androidx.core.view.OneShotPreDrawListener.add(requireView(), () -> {
                    if (canRestorePlaybackFocus(visit)) restore.run();
                });
            }
        }
    }

    @Override
    public void updateSearch(VideoGroup group) {
        if (mCompact) {
            if (mSearchActive && !mShowingRecent && mCompactResults != null) mCompactResults.update(group);
            return;
        }
        if (isComputingLayout(group)) {
            return;
        }

        freeze(true);

        update(group);

        freeze(false);
    }

    @Override
    public void clearSearch() {
        if (mCompact) {
            if (mCompactResults != null) mCompactResults.clear();
            return;
        }
        mSearchQuery = null;

        for (VideoGroupObjectAdapter adapter : mSearchGroupAdapters.values()) {
            adapter.clear();
        }

        mSearchGroupAdapters.clear();

        ObjectAdapter resultsAdapter = getResultsAdapter();

        if (resultsAdapter == null) {
            return;
        }

        int size = resultsAdapter.size();
        int index = 0;

        for (int i = 0; i < size; i++) {
            Object row = resultsAdapter.get(index);
            if (row instanceof ListRow &&
                    ((ListRow) row).getAdapter() instanceof VideoGroupObjectAdapter) {
                // Notify about changes (could help with search autofocus)
                detachAdapter(index);
            } else {
                index++;
            }
        }
    }

    @Override
    public void onSearchStarted(String query) {
        if (!mCompact) return;
        mRequestRunning = true;
        mDebounce.requestStarted(query);
    }

    @Override
    public void onSearchFinished(boolean failed) {
        if (!mCompact || !mSearchActive || mShowingRecent || mCompactResults == null) return;
        mRequestRunning = false;
        if (failed) mDebounce.invalidateRequest();
        mCompactResults.finish(failed);
    }

    @Override
    public void clearSearchTags() {
        clearTags();
    }

    @Override
    public void removeSearchTag(Tag tag) {
        removeTag(tag);
    }

    @Override
    public void setTagsProvider(MediaServiceSearchTagProvider provider) {
        setSearchTagsProvider(provider);
    }

    @Override
    public void startSearch(String searchText) {
        startSearch(searchText, false);
    }

    @Override
    public String getSearchText() {
        return getSearchBarText();
    }

    @Override
    public void startVoiceRecognition() {
        if (!mIntegrated || !mInitializing) startSearch(null, true);
    }

    @Override
    public boolean onQueryTextChange(String newQuery) {
        if (mCompact) return true; // The editor watcher observes changes even when SearchBar defers them.
        loadSearchTags(newQuery);

        // Commit on voice input.
        // Note, that voice detection is far from ideal and may results duplicate search loading.
        if (isVoiceQuery(newQuery)) {
            loadSearchResult(newQuery);
        }

        return true;
    }

    @Override
    public boolean onQueryTextSubmit(String query) {
        if (mCompact) {
            if (mRecentShelf != null) updateCompactDestination(query);
            mDebounce.submit(query);
        } else loadSearchResult(query);
        return true;
    }

    @Override
    protected void focusOnResults() {
        if (!mCompact && mSearchData.isFocusOnResultsEnabled() && !TextUtils.isEmpty(mNewQuery)) {
            super.focusOnResults();
            if (getRowsSupportFragment() != null) {
                // Move selection to the videos (second row)
                getRowsSupportFragment().setSelectedPosition(findResultsIndex());
            }
        }
    }

    /**
     * Usually, but not always: first row - tags, second row is video results
     */
    private int findResultsIndex() {
        ObjectAdapter rows = getResultsAdapter();

        int index = -1;

        for (int i = 0; i < rows.size(); i++) {
            Object row = rows.get(i);
            if (row instanceof ListRow &&
                ((ListRow) row).getAdapter() instanceof VideoGroupObjectAdapter) {
                index = i;
                break;
            }
        }

        return index;
    }

    @Override
    protected void onItemViewClicked(Object item) {
        if (item instanceof Video) {
            mSearchPresenter.onVideoItemClicked((Video) item);
        } else if (item instanceof Tag) {
            startSearch(((Tag) item).tag, false);
        }
    }

    @Override
    protected void onItemViewSelected(Object item) {
        if (item instanceof Video) {
            mSearchPresenter.onVideoItemSelected((Video) item);
            checkScrollEnd((Video) item);
        }
    }

    /**
     * Fix: voice search: autofocus on results (mNewQuery is null)
     */
    @Override
    protected void submitQuery(String query) {
        if (mCompact) {
            if (query != null) onQueryTextSubmit(query);
            return;
        }
        mNewQuery = query;
        super.submitQuery(query);
    }

    @Override
    public void onSearchSettingsClicked() {
        mSearchPresenter.onSearchSettingsClicked();
    }

    private void checkScrollEnd(Video item) {
        VideoGroupObjectAdapter resultsAdapter = getItemResultsAdapter(item);

        if (resultsAdapter == null) {
            return;
        }

        int size = resultsAdapter.size();
        int index = resultsAdapter.indexOf(item);

        if (index > (size - ViewUtil.ROW_SCROLL_CONTINUE_NUM)) {
            mSearchPresenter.onScrollEnd((Video) resultsAdapter.get(size - 1));
        }
    }

    private VideoGroupObjectAdapter getItemResultsAdapter(Video item) {
        for (VideoGroupObjectAdapter adapter : mSearchGroupAdapters.values()) {
            int index = adapter.indexOf(item);

            if (index != -1) {
                return adapter;
            }
        }
        
        return null;
    }

    private void startSearch(String searchText, boolean enableRecognition) {
        mNewQuery = null;

        if (searchText != null) {
            setSearchQuery(searchText, true);
        } else {
            selectAllText();
            if (!mCompact) {
                loadSearchTags("");
                loadSearchResult("");
            }

            if (enableRecognition && isRecognitionAvailable()) {
                startRecognition();
            } else {
                if (!mIntegrated || !mInitializing) focusOnSearchField();
            }
        }

        if (getRowsSupportFragment() != null) {
            // Move selection to the top
            getRowsSupportFragment().setSelectedPosition(0);
        }
    }

    private boolean isRecognitionAvailable() {
        try {
            return SpeechRecognizer.isRecognitionAvailable(getContext());
        } catch (NullPointerException e) {
            // Attempt to invoke virtual method 'android.content.pm.PackageManager android.content.Context.getPackageManager()' on a null object reference
            return false;
        }
    }

    private void update(VideoGroup group) {
        int action = group.getAction();

        if (action == VideoGroup.ACTION_REPLACE) {
            clearSearch();
        } else if (action == VideoGroup.ACTION_SYNC) {
            VideoGroupObjectAdapter adapter = mSearchGroupAdapters.get(group.getId());
            if (adapter != null) {
                adapter.sync(group);
            }
            return;
        }

        if (group.isEmpty()) {
            return;
        }

        HeaderItem rowHeader = new HeaderItem(group.getTitle());
        int mediaGroupId = group.getId(); // Create unique int from category.

        VideoGroupObjectAdapter existingAdapter = mSearchGroupAdapters.get(mediaGroupId);

        if (existingAdapter == null) {
            VideoGroupObjectAdapter mediaGroupAdapter = new VideoGroupObjectAdapter(group, group.isShorts() ? mShortsPresenter : mCardPresenter);

            mSearchGroupAdapters.put(mediaGroupId, mediaGroupAdapter);
            
            attachAdapter(getResultsAdapter().size(), rowHeader, mediaGroupAdapter);
        } else {
            Log.d(TAG, "Continue row %s %s", group.getTitle(), System.currentTimeMillis());

            existingAdapter.add(group); // continue row
        }
    }

    private void loadSearchResult(String searchQuery) {
        // Don't show suggested videos (empty query).
        // They are inaccurate and usually have problems with layout.
        if (!TextUtils.isEmpty(searchQuery) && !searchQuery.equals(mSearchQuery)) {
            mSearchQuery = searchQuery;
            mSearchPresenter.onSearch(searchQuery);
        }
    }

    /**
     * Check that previous query is null
     */
    private boolean isVoiceQuery(String newQuery) {
        if (TextUtils.isEmpty(newQuery)) {
            mNewQuery = null;
            return false;
        }

        boolean isVoice = mNewQuery == null && newQuery.length() > 1;

        mNewQuery = newQuery;

        return isVoice;
    }

    private int findPositionById(int id) {
        if (getResultsAdapter() != null) {
            VideoGroupObjectAdapter needed = mSearchGroupAdapters.get(id);
            for (int i = 0; i < getResultsAdapter().size(); i++) {
                Object row = getResultsAdapter().get(i);

                if (row instanceof ListRow) {
                    // Could be one of those: TagAdapter, VideoGroupObjectAdapter
                    ObjectAdapter adapter = ((ListRow) row).getAdapter();
                    if (adapter == needed) {
                        return i;
                    }
                }
            }
        }

        return -1;
    }

    private boolean isComputingLayout(VideoGroup group) {
        int action = group.getAction();

        // Attempt to fix: IllegalStateException: Cannot call this method while RecyclerView is computing a layout or scrolling
        if (action == VideoGroup.ACTION_SYNC && getRowsSupportFragment() != null && getRowsSupportFragment().getVerticalGridView() != null) {
            int position = findPositionById(group.getId());
            if (position != -1) {
                RecyclerView.ViewHolder viewHolder = getRowsSupportFragment().getVerticalGridView().findViewHolderForAdapterPosition(position);
                if (viewHolder != null) {
                    Object nestedRecyclerView = Helpers.getField(viewHolder, "mNestedRecyclerView");
                    if (nestedRecyclerView instanceof WeakReference) {
                        Object recyclerView = ((WeakReference<?>) nestedRecyclerView).get();
                        return recyclerView instanceof RecyclerView && ((RecyclerView) recyclerView).isComputingLayout();
                    }
                }
            }
        }

        return false;
    }

    public void onFinish() {
        if (mCompact) {
            mDebounce.cancel();
            mSearchHandler.removeCallbacks(mReadInput);
            mSearchActive = false;
            if (mCompactResults != null) mCompactResults.setActive(false);
            mSearchPresenter.disposeActions();
        }
        mSearchPresenter.onFinish();
    }

    @Override
    public void finishReally() {
        if (mIntegrated) {
            BrowseFragment browse = (BrowseFragment) getParentFragment();
            if (browse != null && browse.getView() != null) browse.getView().post(browse::closeIntegratedSearch);
            return;
        }
        LeanbackActivity activity = (LeanbackActivity) getActivity();

        if (activity != null) {
            activity.finishReally();
        }
    }

    private final class ItemViewLongPressedListener implements OnItemLongPressedListener {
        @Override
        public void onItemLongPressed(Presenter.ViewHolder itemViewHolder, Object item) {
            if (item instanceof Video) {
                mSearchPresenter.onVideoItemLongClicked((Video) item);
            } else if (item instanceof Tag) {
                mSearchPresenter.onTagLongClicked((Tag) item);
                //startSearch(((Tag) item).tag, false);
            }
        }
    }
}
