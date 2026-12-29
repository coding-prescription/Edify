package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.os.Bundle;
import androidx.recyclerview.widget.RecyclerView;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyWaveform;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
import android.widget.TextView;

import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.VerticalGridPresenter;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites.SortOrder;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseFragment;
import com.liskovsoft.smartyoutubetv2.tv.presenter.LocalSongRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A stationary collection panel beside the independently scrolled Leanback track list. */
public final class LocalLikesFragment extends VideoGridFragment {
    private TextView sort;
    private View play;
    private View shuffle;
    private View search;
    private TextView summary;
    private VideoGroup visibleGroup;
    private PlaybackPresenter playback;
    private String activeId;
    private final Runnable refreshPlayback = this::refreshPlaybackIndicator;
    private final Runnable playbackChanged = () -> {
        View root = getView();
        if (root == null) return;
        root.removeCallbacks(refreshPlayback);
        root.post(refreshPlayback);
    };
    private String sortOriginId;
    private int sortOriginPosition;
    private View pressedRow;
    private Object pressedRowId;
    private String movingId;
    private int origin, destination;
    private boolean awaitingLift;
    private final Runnable lift = () -> {
        if (pressedRow != null && pressedRow.hasFocus() && pressedRow.isShown()
                && pressedRow.hasWindowFocus() && Objects.equals(pressedRowId,
                pressedRow.findViewById(R.id.edify_local_heart).getTag())) {
            beginReorder((String) pressedRowId, true);
        }
    };

    private View pressedHeart;
    private Object pressedSong;
    private int heldHorizontalKey = KeyEvent.KEYCODE_UNKNOWN;
    private long focusRevision;
    private View empty;
    private boolean hasSnapshot;
    private boolean libraryEmpty;
    private boolean pendingFirstSongFocus;
    private VideoGroup pendingUpdate;
    private final Runnable applyPendingUpdate = () -> {
        VideoGroup latest = pendingUpdate;
        pendingUpdate = null;
        if (latest != null && getView() != null) update(latest);
    };

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        return inflater.inflate(R.layout.edify_local_library, container, false);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        super.onViewCreated(view, state);
        sort = view.findViewById(R.id.edify_local_sort);
        empty = view.findViewById(R.id.edify_local_empty);
        play = view.findViewById(R.id.edify_likes_play);
        shuffle = view.findViewById(R.id.edify_likes_shuffle);
        summary = view.findViewById(R.id.edify_likes_summary);
        search = view.findViewById(R.id.edify_local_empty_search);
        search.setOnClickListener(v -> {
            if (getParentFragment() instanceof BrowseFragment
                    && ((BrowseFragment) getParentFragment()).openIntegratedSearch()) return;
            SearchPresenter.instance(requireContext()).startSearch(null);
        });
        play.setOnClickListener(v -> playCollection(false));
        shuffle.setOnClickListener(v -> playCollection(true));
        sort.setOnClickListener(v -> showSortOptions());
        for (View control : new View[]{play, shuffle, sort, search}) control.setOnKeyListener(this::routeControlKey);

        View content = view.findViewById(R.id.edify_local_header_content);
        content.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int inset = rowSideInset(r - l);
            if (v.getPaddingLeft() != inset) v.setPadding(inset, 0, inset, 0);
        });
        View panel = view.findViewById(R.id.edify_likes_collection);
        View cover = panel.findViewById(R.id.edify_likes_cover);
        panel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            ViewGroup.LayoutParams coverParams = cover.getLayoutParams();
            int size = coverSize(r - l, b - t, dp(165), dp(235));
            if (coverParams.height != size || coverParams.width != size) {
                coverParams.width = size;
                coverParams.height = size;
                cover.setLayoutParams(coverParams);
            }
        });

        playback = PlaybackPresenter.instance(requireContext());
        playback.addBackgroundHeaderListener(playbackChanged);
        RecyclerView.ItemAnimator moves = getBrowseGrid().getItemAnimator();
        if (moves != null) {
            moves.setMoveDuration(175);
            getBrowseGrid().addItemDecoration(new EdifyLikesTrackRow.MoveTrail());
        }
        getBrowseGrid().addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView view, int dx, int dy) {
                if (activeId != null) refreshPlaybackIndicator();
            }
        });
        refreshPlaybackIndicator();
        updateChrome();
        if (pendingFirstSongFocus) requestFirstSongFocus();
    }

    @Override
    protected LongClickPresenter createCardPresenter() {
        return new LocalSongRowPresenter() {
            @Override protected int rowLayout() { return R.layout.edify_likes_track_row; }

            @Override protected int thumbnailWidthDp() { return 64; }

            @Override protected int thumbnailHeightDp() { return 36; }

            @Override public void onBindViewHolder(ViewHolder holder, Object item) {
                super.onBindViewHolder(holder, item);
                Video song = (Video) item;
                if (song.getDurationMs() < 1000) {
                    holder.view.findViewById(R.id.edify_local_duration).setVisibility(View.INVISIBLE);
                }
                updatePlaybackIndicator(holder.view);
            }

            @Override public void onUnbindViewHolder(ViewHolder holder) {
                ((EdifyLikesTrackRow) holder.view).setMovingLike(false);
                ((EdifyLikesTrackRow) holder.view).resetGlow();
                ((EdifyWaveform) holder.view.findViewById(R.id.edify_likes_playing)).setMoving(false);
                super.onUnbindViewHolder(holder);
            }
        };
    }

    @Override
    protected int getColumnCount() {
        return 1;
    }

    @Override
    protected VerticalGridPresenter createGridPresenter() {
        return new VerticalGridPresenter(FocusHighlight.ZOOM_FACTOR_NONE, false) {
            @Override
            protected ViewHolder createGridViewHolder(ViewGroup parent) {
                enableChildRoundedCorners(false);
                setShadowEnabled(false);
                VerticalGridView grid = new VerticalGridView(parent.getContext()) {
                    @Override
                    public View focusSearch(View focused, int direction) {
                        if (direction == View.FOCUS_UP && getSelectedPosition() == 0) {
                            View target = aboveFirstSong();
                            if (target != null) return target;
                        }
                        return super.focusSearch(focused, direction);
                    }
                };
                grid.setId(R.id.browse_grid);
                grid.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                // Zero means divide the measured content width among the columns. There is one column.
                grid.setColumnWidth(0);
                grid.setOnKeyInterceptListener(event -> routeRowKey(grid, event));
                int gutter = EdifyLikesTrackRow.glowInset(grid.getResources().getDisplayMetrics().density);
                grid.setPadding(0, gutter, 0, gutter);
                grid.setClipToPadding(false);
                grid.setVerticalFadingEdgeEnabled(false);
                grid.setVerticalSpacing(0);
                grid.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_BOTH_EDGE);
                return new ViewHolder(grid);
            }
        };
    }

    @Override
    public void update(VideoGroup group) {
        if (movingId != null) {
            // A metadata repair or library refresh must not replace the preview mid-move.
            pendingUpdate = group;
            return;
        }
        if (getBrowseGrid() != null && getBrowseGrid().isComputingLayout()) {
            pendingUpdate = group;
            getBrowseGrid().removeCallbacks(applyPendingUpdate);
            getBrowseGrid().post(applyPendingUpdate);
            return;
        }
        pendingUpdate = null;
        if (hasSnapshot && getAdapter() instanceof VideoGroupObjectAdapter
                && ((VideoGroupObjectAdapter) getAdapter()).updateLocalLibraryMetadata(group)) {
            visibleGroup = group;
            updateChrome();
            return;
        }
        long revision = ++focusRevision;
        int position = getPosition();
        Video selected = getAdapter() != null && position >= 0 && position < getAdapter().size()
                ? (Video) getAdapter().get(position) : null;
        View focused = getBrowseGrid() == null ? null : getBrowseGrid().findFocus();
        boolean gridFocused = focused != null;
        boolean heartFocused = gridFocused && focused.getId() == R.id.edify_local_heart;
        visibleGroup = group;
        List<Video> songs = group.getVideos();
        super.update(group);
        hasSnapshot = true;
        libraryEmpty = group.isEmpty();
        updateChrome();
        if (pendingFirstSongFocus && sort != null) {
            pendingFirstSongFocus = false;
            if (sort.hasFocus()) {
                requestFirstSongFocus();
                return;
            }
        }
        if (libraryEmpty) {
            if (gridFocused && sort != null) sort.requestFocus();
        } else if (selected != null) {
            int next = selectionAfterRefresh(group.getVideos(), selected.videoId, position);
            setPosition(next);
            if (gridFocused) {
                boolean sameTrack = songs.get(next).videoId.equals(selected.videoId);
                focusRow(getBrowseGrid(), next, revision, heartFocused && sameTrack);
            }
        }
    }

    public void requestFirstSongFocus() {
        VerticalGridView grid = getBrowseGrid();
        pendingFirstSongFocus = sort == null || grid == null || !hasSnapshot;
        if (sort == null || grid == null) return;
        int first = hasSnapshot ? entryPosition(getAdapter().size()) : -1;
        if (first < 0) {
            sort.requestFocus();
        } else {
            focusRow(grid, first, ++focusRevision);
        }
    }

    static int entryPosition(int songCount) {
        return songCount > 0 ? 0 : -1;
    }

    private void focusRow(VerticalGridView grid, int position, long revision) {
        focusRow(grid, position, revision, false);
    }

    private void focusRow(VerticalGridView grid, int position, long revision, boolean heart) {
        grid.setSelectedPosition(position, holder -> {
            if (holder != null && grid == getBrowseGrid() && revision == focusRevision) {
                View target = holder.itemView.findViewById(heart ? R.id.edify_local_heart : R.id.edify_local_song);
                if (target != null) target.requestFocus();
            }
        });
    }

    static int rowSideInset(int availableWidth) {
        return Math.round(availableWidth * 0.05f);
    }

    private View aboveFirstSong() {
        if (getParentFragment() instanceof BrowseFragment) {
            View tab = ((BrowseFragment) getParentFragment()).activeNavigationTab();
            if (tab != null) return tab;
        }
        return sort;
    }

    private void beginReorder(String id, boolean keyStillDown) {
        VerticalGridView grid = getBrowseGrid();
        int index = grid.getSelectedPosition();
        if (id == null || index < 0 || index >= getAdapter().size()
                || !id.equals(((Video) getAdapter().get(index)).videoId)) return;
        movingId = id;
        awaitingLift = keyStillDown;
        origin = destination = index;
        pressedRow = null;
        pressedRowId = null;
        ++focusRevision;
        grid.stopScroll();
        refreshPlaybackIndicator();
        summary.setText(R.string.edify_move_like);
    }

    private boolean reorderKey(VerticalGridView grid, KeyEvent event, boolean confirm) {
        int key = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (confirm) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                if (event.isCanceled()) cancelReorder();
                else if (awaitingLift) awaitingLift = false;
                else finishReorder(true);
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (down && !grid.isComputingLayout()) {
                int next = destination + (key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
                if (((VideoGroupObjectAdapter) getAdapter()).moveLike(destination, next, movingId)) {
                    destination = next;
                    grid.setSelectedPositionSmooth(next);
                }
            }
            return true;
        }
        return key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT
                || key == KeyEvent.KEYCODE_MENU;
    }

    public boolean cancelReorder() {
        if (movingId == null) return false;
        finishReorder(false);
        return true;
    }

    private void finishReorder(boolean save) {
        VideoGroupObjectAdapter adapter = (VideoGroupObjectAdapter) getAdapter();
        boolean changed = destination != origin;
        if (!save && changed) adapter.moveLike(destination, origin, movingId);
        String id = movingId;
        movingId = null;
        awaitingLift = false;
        refreshPlaybackIndicator();
        if (save && changed) {
            List<String> ids = new ArrayList<>(adapter.size());
            for (int i = 0; i < adapter.size(); i++) ids.add(((Video) adapter.get(i)).videoId);
            pendingUpdate = null;
            BrowsePresenter.instance(requireContext()).useCustomLikesOrder(ids);
        } else if (pendingUpdate != null) {
            applyPendingUpdate.run();
        }
        updateChrome();
        if (getBrowseGrid().hasFocus() && visibleGroup != null && !visibleGroup.isEmpty()) {
            int position = selectionAfterRefresh(visibleGroup.getVideos(), id, save ? destination : origin);
            focusRow(getBrowseGrid(), position, ++focusRevision);
        }
    }

    private boolean routeRowKey(VerticalGridView grid, KeyEvent event) {
        View focused = grid.findFocus();
        int key = event.getKeyCode();
        int action = event.getAction();
        boolean heartFocused = focused != null && focused.getId() == R.id.edify_local_heart;
        boolean confirm = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_BUTTON_A;
        if (movingId != null) return reorderKey(grid, event, confirm);
        boolean songFocused = focused != null && focused.getId() == R.id.edify_local_song;
        if (songFocused && key == KeyEvent.KEYCODE_MENU) {
            if (action == KeyEvent.ACTION_UP && !event.isCanceled()) focused.performLongClick();
            return true;
        }
        if (confirm && (songFocused || pressedRow != null)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0 && songFocused) {
                grid.removeCallbacks(lift);
                pressedRow = focused;
                grid.postDelayed(lift, ViewConfiguration.getLongPressTimeout());
                pressedRowId = focused.findViewById(R.id.edify_local_heart).getTag();
            } else if (action == KeyEvent.ACTION_UP) {
                grid.removeCallbacks(lift);
                View target = pressedRow;
                Object id = pressedRowId;
                pressedRow = null;
                pressedRowId = null;
                if (songFocused && shouldRemoveOnRelease(target, id, focused,
                        focused.findViewById(R.id.edify_local_heart).getTag(), event.isCanceled())) {
                    if (isLongPress(event.getEventTime() - event.getDownTime(), ViewConfiguration.getLongPressTimeout())) {
                        beginReorder((String) id, false);
                    } else {
                        focused.performClick();
                    }
                }
            }
            return true;
        }
        if (confirm && (heartFocused || pressedHeart != null)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                pressedHeart = heartFocused ? focused : null;
                pressedSong = heartFocused ? focused.getTag() : null;
                return heartFocused;
            }
            if (action == KeyEvent.ACTION_UP) {
                View target = pressedHeart;
                Object song = pressedSong;
                pressedHeart = null;
                pressedSong = null;
                if (heartFocused && shouldRemoveOnRelease(target, song, focused, focused.getTag(), event.isCanceled())) {
                    focused.performClick();
                }
            }
            return true;
        }

        if (action == KeyEvent.ACTION_UP && key == heldHorizontalKey && key != KeyEvent.KEYCODE_UNKNOWN) {
            heldHorizontalKey = KeyEvent.KEYCODE_UNKNOWN;
            return true;
        }
        if (action != KeyEvent.ACTION_DOWN || focused == null) return false;
        if (event.getRepeatCount() > 0 && key == heldHorizontalKey) return true;
        if (heartFocused && (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN)) {
            int next = grid.getSelectedPosition() + (key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
            if (next < 0) {
                View target = aboveFirstSong();
                if (target != null) target.requestFocus();
            } else if (next >= 0 && next < getAdapter().size()) focusRow(grid, next, ++focusRevision);
            return true;
        }
        switch (horizontalTarget(key, focused.getId() == R.id.edify_local_song, heartFocused)) {
            case HEART:
                focused.findViewById(R.id.edify_local_heart).requestFocus();
                break;
            case SONG:
                ((View) focused.getParent()).requestFocus();
                break;
            case COLLECTION:
                sortOriginId = (String) focused.findViewById(R.id.edify_local_heart).getTag();
                sortOriginPosition = grid.getSelectedPosition();
                if (sort != null) sort.requestFocus();
                break;
            case STOP:
                break;
            default:
                return false;
        }
        heldHorizontalKey = key;
        return true;
    }

    enum HorizontalTarget { DEFAULT, SONG, HEART, COLLECTION, STOP }

    static HorizontalTarget horizontalTarget(int key, boolean song, boolean heart) {
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (heart) return HorizontalTarget.STOP;
            if (song) return HorizontalTarget.HEART;
        }
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (heart) return HorizontalTarget.SONG;
            if (song) return HorizontalTarget.COLLECTION;
        }
        return HorizontalTarget.DEFAULT;
    }

    static boolean isLongPress(long heldMillis, int timeout) {
        return heldMillis >= timeout;
    }

    static boolean shouldRemoveOnRelease(Object pressed, Object pressedId, Object focused, Object focusedId, boolean canceled) {
        return !canceled && pressed == focused && pressedId != null && Objects.equals(pressedId, focusedId);
    }

    static int selectionAfterRefresh(List<Video> songs, String selectedId, int oldPosition) {
        for (int i = 0; i < songs.size(); i++) {
            if (songs.get(i).videoId.equals(selectedId)) return i;
        }
        return songs.isEmpty() ? -1 : Math.min(Math.max(oldPosition, 0), songs.size() - 1);
    }

    private void updateChrome() {
        if (sort == null) return;
        SortOrder order = BrowsePresenter.instance(requireContext()).getLocalLikesSort();
        int label = LocalFavorites.usesCustomOrder(requireContext()) ? R.string.edify_custom_likes : sortLabel(order);
        sort.setText(getString(R.string.edify_local_likes_sort_status, getString(label)));
        empty.setVisibility(hasSnapshot && libraryEmpty ? View.VISIBLE : View.GONE);
        getBrowseGrid().setVisibility(hasSnapshot && !libraryEmpty ? View.VISIBLE : View.INVISIBLE);
        boolean canPlay = hasSnapshot && !libraryEmpty;
        if (!canPlay && (play.hasFocus() || shuffle.hasFocus())) sort.requestFocus();
        play.setEnabled(canPlay);
        play.setFocusable(canPlay);
        shuffle.setEnabled(canPlay);
        shuffle.setFocusable(canPlay);
        LocalFavorites.Library library = BrowsePresenter.instance(requireContext()).getLocalLikesLibrary();
        summary.setText(hasSnapshot && library != null ? collectionSummary(library) : "");

    }

    private String collectionSummary(LocalFavorites.Library library) {
        int count = library.songCount();
        String songs = getResources().getQuantityString(R.plurals.edify_likes_song_count, count, count);
        long seconds = library.knownDurationMs() / 1000;
        if (seconds == 0) return songs;
        long hours = seconds / 3600;
        long minutes = seconds / 60 % 60;
        String hourText = getResources().getQuantityString(R.plurals.edify_likes_duration_hours,
                hours == 1 ? 1 : 2, hours);
        String duration = hours > 0 ? minutes > 0
                ? getString(R.string.edify_likes_duration_hours_minutes, hourText, minutes) : hourText
                : minutes > 0 ? getString(R.string.edify_likes_duration_minutes, minutes)
                : getString(R.string.edify_likes_duration_seconds, seconds);
        if (library.timedSongs() < count) duration = getString(R.string.edify_likes_approximate_duration, duration);
        return getString(R.string.edify_likes_runtime_summary, songs, duration);
    }

    private void playCollection(boolean shuffled) {
        BrowsePresenter.instance(requireContext()).playLocalLikes(visibleGroup, shuffled);
    }

    static int coverSize(int width, int height, int controlsHeight, int preferredMax) {
        return Math.max(0, Math.min(Math.min(width, preferredMax), height - controlsHeight));
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    enum Control { PLAY, SHUFFLE, SORT, SEARCH, TRACK, HEADER, STAY }

    static Control controlTarget(Control source, int key, boolean empty) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (source == Control.SEARCH) return Control.SORT;
                if (source == Control.SORT && !empty) return Control.PLAY;
                return Control.HEADER;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (source == Control.PLAY || source == Control.SHUFFLE) return Control.SORT;
                if (source == Control.SORT) return empty ? Control.SEARCH : Control.TRACK;
                return Control.STAY;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (source == Control.SHUFFLE) return Control.PLAY;
                if (source == Control.SEARCH) return Control.SORT;
                return Control.STAY;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (source == Control.PLAY) return Control.SHUFFLE;
                if (source == Control.SEARCH) return Control.STAY;
                return empty ? Control.SEARCH : Control.TRACK;
            default:
                return null;
        }
    }

    private boolean routeControlKey(View view, int key, KeyEvent event) {
        Control source = view == play ? Control.PLAY : view == shuffle ? Control.SHUFFLE
                : view == sort ? Control.SORT : Control.SEARCH;
        Control target = controlTarget(source, key, !hasSnapshot || libraryEmpty);
        if (target == null) return false;
        if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0) return true;
        switch (target) {
            case PLAY: play.requestFocus(); break;
            case SHUFFLE: shuffle.requestFocus(); break;
            case SORT: sort.requestFocus(); break;
            case SEARCH: search.requestFocus(); break;
            case TRACK:
                int position = sortReturnPosition(getAdapter().size(),
                        i -> ((Video) getAdapter().get(i)).videoId, sortOriginId, sortOriginPosition);
                if (position >= 0) focusRow(getBrowseGrid(), position, ++focusRevision);
                break;
            case HEADER:
                if (getParentFragment() instanceof BrowseFragment) {
                    ((BrowseFragment) getParentFragment()).focusActiveNavigationTab();
                }
                break;
            default: break;
        }
        return true;
    }

    @Override public void onResume() {
        super.onResume();
        refreshPlaybackIndicator();
    }

    private void refreshPlaybackIndicator() {
        if (playback == null || getBrowseGrid() == null) return;
        Video active = playback.getReturnableVideo();
        activeId = active == null ? null : active.videoId;
        VerticalGridView grid = getBrowseGrid();
        for (int i = 0; i < grid.getChildCount(); i++) updatePlaybackIndicator(grid.getChildAt(i));
    }

    static boolean identifiesActiveTrack(String active, Object row) {
        return active != null && active.equals(row);
    }

    private void updatePlaybackIndicator(View row) {
        View indicator = row.findViewById(R.id.edify_likes_playing);
        View heart = row.findViewById(R.id.edify_local_heart);
        View song = row.findViewById(R.id.edify_local_song);
        if (song instanceof EdifyLikesTrackRow && heart != null) {
            ((EdifyLikesTrackRow) song).setMovingLike(movingId != null && movingId.equals(heart.getTag()));
        }
        if (indicator != null && heart != null) {
            boolean current = identifiesActiveTrack(activeId, heart.getTag());
            indicator.setVisibility(current ? View.VISIBLE : View.INVISIBLE);
            ((EdifyWaveform) indicator).setMoving(current && playback != null && playback.isPlaying());
        }
    }

    interface SongIdAt {
        String get(int position);
    }

    static int sortReturnPosition(int count, SongIdAt songId, String originId, int fallback) {
        if (originId == null) return entryPosition(count);
        for (int i = 0; i < count; i++) {
            if (originId.equals(songId.get(i))) return i;
        }
        return count == 0 ? -1 : Math.max(0, Math.min(fallback, count - 1));
    }

    private void showSortOptions() {
        BrowsePresenter browse = BrowsePresenter.instance(requireContext());
        SortOrder selected = browse.getLocalLikesSort();
        List<OptionItem> options = new ArrayList<>();
        boolean custom = LocalFavorites.usesCustomOrder(requireContext());
        if (LocalFavorites.hasCustomOrder(requireContext())) {
            options.add(UiOptionItem.from(getString(R.string.edify_custom_likes), option -> {
                if (option.isSelected() && !custom) browse.useCustomLikesOrder(null);
            }, custom));
        }
        for (SortOrder order : new SortOrder[]{SortOrder.NEWEST, SortOrder.OLDEST, SortOrder.ALPHABETICAL}) {
            options.add(UiOptionItem.from(getString(sortLabel(order)), option -> {
                if (option.isSelected() && (custom || order != browse.getLocalLikesSort())) {
                    sortOriginId = null;
                    browse.setLocalLikesSort(order);
                }
            }, !custom && order == selected));
        }
        AppDialogPresenter dialog = AppDialogPresenter.instance(requireContext());
        dialog.appendRadioCategory(getString(R.string.edify_local_likes_sort), options);
        dialog.showDialog(() -> {
            if (sort != null && sort.isShown()) sort.requestFocus();
        });
    }

    private int sortLabel(SortOrder order) {
        if (order == SortOrder.NEWEST) return R.string.edify_local_likes_newest;
        if (order == SortOrder.OLDEST) return R.string.edify_local_likes_oldest;
        return R.string.edify_local_likes_alphabetical;
    }

    @Override public void onPause() {
        if (getBrowseGrid() != null) getBrowseGrid().removeCallbacks(lift);
        pressedRow = null;
        pressedRowId = null;
        cancelReorder();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (getBrowseGrid() != null) getBrowseGrid().removeCallbacks(applyPendingUpdate);
        if (playback != null) playback.removeBackgroundHeaderListener(playbackChanged);
        if (getView() != null) getView().removeCallbacks(refreshPlayback);
        playback = null;
        activeId = null;
        pendingUpdate = null;
        pendingFirstSongFocus = false;
        pressedRow = null;
        pressedRowId = null;
        pressedHeart = null;
        pressedSong = null;
        heldHorizontalKey = KeyEvent.KEYCODE_UNKNOWN;
        sortOriginId = null;
        sort = null;
        empty = null;
        play = null;
        shuffle = null;
        search = null;
        summary = null;
        super.onDestroyView();
    }
}
