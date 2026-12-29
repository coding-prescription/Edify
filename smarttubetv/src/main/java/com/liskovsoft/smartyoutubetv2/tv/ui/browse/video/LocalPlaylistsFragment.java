package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.KeyEvent;
import androidx.leanback.widget.RowPresenter;
import android.view.View;
import android.view.ViewGroup;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseFragment;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.DiffCallback;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.VerticalGridPresenter;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.PlaylistCatalogContinuation;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.EdifyPlaylistCatalog;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalPlaylists;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;
import com.liskovsoft.smartyoutubetv2.common.utils.EdifyPlaylistDialogs;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.LocalSongRowPresenter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Random;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;
import io.reactivex.disposables.SerialDisposable;

/** One Playlists page for all display modes. Account cursors belong to this page and mode. */
public final class LocalPlaylistsFragment extends VideoRowsFragment {
    private final List<VideoGroup> accountGroups = new ArrayList<>();
    private final LinkedHashMap<String, Video> accountItems = new LinkedHashMap<>();
    private final SerialDisposable accountSubscription = new SerialDisposable();
    private ArrayObjectAdapter catalog;
    private ArrayObjectAdapter account;
    private ListRow localRow;
    private ListRow accountRow;
    private ListRow accountOnlyRow;
    private ArrayObjectAdapter trackAdapter;
    private Disposable catalogSubscription;
    private Disposable tracksSubscription;
    private final SerialDisposable accountPlayback = new SerialDisposable();
    private View shelf;
    private View sortButton;
    private View modifyButton;
    private boolean modifying;
    private String modifyOrigin;
    private int focusControl;
    private Button trackSort;
    private LocalFavorites.Library trackLibrary;
    private String trackSortOrigin;
    private TextView catalogStatus;
    private View details;
    private TextView title;
    private TextView empty;
    private View back;
    private VerticalGridView trackGrid;
    private LocalPlaylists.Entry openPlaylist;
    private List<LocalPlaylists.Entry> localItems = Collections.emptyList();
    private List<Video> tracks = Collections.emptyList();
    private boolean tracksReady;
    private boolean pendingCatalogEntry;
    private Long openedCard;
    private Runnable pendingPlayback;
    private LocalPlaylists.Mode mode;
    private MediaGroup accountCursor;
    private long catalogGeneration;
    private boolean loadingAccount;
    private boolean accountFailed;
    private boolean accountSignedIn;
    private String lastLocalCard;
    private String lastAccountCard;
    private String sortOriginId;
    private boolean sortOriginLocal;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        catalog = new ArrayObjectAdapter(new CatalogPresenter());
        account = new ArrayObjectAdapter(new CatalogPresenter());
        localRow = new ListRow(catalog);
        accountRow = new ListRow(new HeaderItem(getString(R.string.edify_account_playlists)), account);
        accountOnlyRow = new ListRow(account);
    }

    @Override
    protected boolean useDefaultCardCorners() {
        return false;
    }

    @Override
    protected ListRowPresenter createRowPresenter() {
        ListRowPresenter presenter = new ListRowPresenter(FocusHighlight.ZOOM_FACTOR_NONE, false) {
            @Override protected void initializeRowViewHolder(RowPresenter.ViewHolder holder) {
                super.initializeRowViewHolder(holder);
                HorizontalGridView grid = ((ListRowPresenter.ViewHolder) holder).getGridView();
                int edge = EdifyPlaylistGalleryCard.edgePadding(grid.getContext());
                grid.setHorizontalSpacing(0);
                grid.setPaddingRelative(edge, grid.getPaddingTop(), edge, grid.getPaddingBottom());
            }

            @Override protected void onBindRowViewHolder(RowPresenter.ViewHolder holder, Object item) {
                super.onBindRowViewHolder(holder, item);
                showCatalogHeading(holder);
            }

            @Override protected void onRowViewExpanded(RowPresenter.ViewHolder holder, boolean expanded) {
                super.onRowViewExpanded(holder, expanded);
                showCatalogHeading(holder);
            }

            @Override protected void onRowViewSelected(RowPresenter.ViewHolder holder, boolean selected) {
                super.onRowViewSelected(holder, selected);
                showCatalogHeading(holder);
            }
        };
        presenter.setShadowEnabled(false);
        presenter.setSelectEffectEnabled(false);
        return presenter;
    }

    private void showCatalogHeading(RowPresenter.ViewHolder holder) {
        if (holder.getRow() == accountRow && mode == LocalPlaylists.Mode.MERGE
                && holder.getHeaderViewHolder() != null) {
            View heading = holder.getHeaderViewHolder().view;
            heading.setVisibility(View.VISIBLE);
            if (heading.getParent() instanceof View) ((View) heading.getParent()).setVisibility(View.VISIBLE);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        LinearLayout collection = new LinearLayout(requireContext());
        collection.setOrientation(LinearLayout.VERTICAL);
        View toolbar = inflater.inflate(R.layout.edify_playlist_catalog_toolbar, collection, false);
        collection.addView(toolbar);
        sortButton = toolbar.findViewById(R.id.edify_playlist_sort);
        catalogStatus = toolbar.findViewById(R.id.edify_playlist_catalog_status);
        sortButton.setOnClickListener(v -> showSortOptions());
        sortButton.setOnLongClickListener(v -> openOriginOptions());
        modifyButton = toolbar.findViewById(R.id.edify_playlist_modify);
        modifyButton.setOnClickListener(v -> setModify(!modifying, true));
        modifyButton.setOnKeyListener(this::routeToolbar);
        sortButton.setOnKeyListener(this::routeToolbar);
        collection.addView(super.onCreateView(inflater, collection, state), new LinearLayout.LayoutParams(-1, 0, 1));
        shelf = collection;
        collection.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft && getVerticalGridView() != null) {
                VerticalGridView grid = getVerticalGridView();
                for (int i = 0; i < grid.getChildCount(); i++) grid.getChildAt(i).requestLayout();
            }
        });

        FrameLayout root = new FrameLayout(requireContext());
        root.addView(shelf, new FrameLayout.LayoutParams(-1, -1));
        details = inflater.inflate(R.layout.edify_local_playlist_tracks, root, false);
        root.addView(details);
        title = details.findViewById(R.id.edify_playlist_title);
        empty = details.findViewById(R.id.edify_playlist_empty);
        back = details.findViewById(R.id.edify_playlist_back);
        back.setOnClickListener(v -> closePlaylist());
        trackSort = details.findViewById(R.id.edify_playlist_track_sort);
        trackSort.setOnClickListener(v -> showTrackSortOptions());
        trackSort.setOnKeyListener((v, key, event) -> {
            if (key == KeyEvent.KEYCODE_DPAD_UP) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && getParentFragment() instanceof BrowseFragment) {
                    ((BrowseFragment) getParentFragment()).focusActiveNavigationTab();
                }
                return true;
            }
            if (key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_DOWN) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (tracks.isEmpty() && key == KeyEvent.KEYCODE_DPAD_LEFT) back.requestFocus();
                else focusTrack(key == KeyEvent.KEYCODE_DPAD_LEFT ? trackSortOrigin : null, 0);
            }
            return true;
        });
        back.setOnKeyListener((v, key, event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) trackSort.requestFocus();
            return true;
        });
        setupTracks(details.findViewById(R.id.edify_playlist_track_dock));
        details.setVisibility(View.GONE);
        return root;
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        super.onViewCreated(view, state);
        VerticalGridView grid = getVerticalGridView();
        grid.setPadding(grid.getPaddingLeft(), 0, grid.getPaddingRight(), grid.getPaddingBottom());
        alignCatalogViewport(grid);
        sortButton.setNextFocusDownId(grid.getId());
        grid.setOnKeyInterceptListener(event -> {
            if (event.getAction() != android.view.KeyEvent.ACTION_DOWN
                    || event.getKeyCode() != android.view.KeyEvent.KEYCODE_DPAD_UP
                    || grid.getSelectedPosition() != 0) return false;
            if (grid.findFocus() instanceof Button) return false;
            rememberSortOrigin();
            return sortButton.requestFocus();
        });
        refreshMode(false);
    }

    @Override
    public void setAlignment(int top) {
        super.setAlignment(top);
        if (getVerticalGridView() != null) alignCatalogViewport(getVerticalGridView());
    }

    private static void alignCatalogViewport(VerticalGridView grid) {
        grid.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_LOW_EDGE);
        grid.setWindowAlignmentOffset(0);
        grid.setWindowAlignmentOffsetPercent(0);
        grid.setItemAlignmentOffsetPercent(0);
    }

    public boolean requestContentFocus() {
        if (sortButton == null) return false;
        if (openPlaylist != null) {
            if (tracks.isEmpty()) return trackSort.requestFocus();
            focusTrack(null, 0);
            return true;
        }
        pendingCatalogEntry = catalog.size() + account.size() == 0;
        if (!pendingCatalogEntry) {
            int row = account.size() > 0 && catalog.size() == 1 && localItems.isEmpty() ? 1 : 0;
            ArrayObjectAdapter adapter = row == 1 || catalog.size() == 0 ? account : catalog;
            focusCatalog(row, adapter, ((Card) adapter.get(0)).id);
            return true;
        }
        return sortButton.requestFocus();
    }

    public boolean exitModify() {
        if (!modifying) return false;
        setModify(false, true);
        return true;
    }

    public void leaveCatalog() {
        setModify(false, false);
    }

    private void setModify(boolean enabled, boolean restore) {
        if (enabled == modifying || enabled && localItems.isEmpty()) return;
        modifying = enabled;
        if (enabled) {
            modifyOrigin = lastLocalCard;
            sortOriginLocal = true;
            sortOriginId = null;
            accountPlayback.set(null);
        }
        if (getView() == null) return;
        renderCatalog();
        if (!enabled && restore) focusCatalog(0, catalog, modifyOrigin);
    }

    private void createPlaylist() {
        if (mode != null && mode.showLocal()) EdifyPlaylistDialogs.create(requireContext(), null);
    }

    private boolean routeToolbar(View source, int key, KeyEvent event) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0) return true;
                break;
            default:
                return false;
        }
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && source == sortButton && modifyButton.isShown()) modifyButton.requestFocus();
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT && source == modifyButton) sortButton.requestFocus();
        if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (modifying && source == modifyButton) {
                focusCatalog(0, catalog, Card.CREATE.id.equals(lastLocalCard) ? null : lastLocalCard);
            }
            else returnFromSort();
        }
        if (key == KeyEvent.KEYCODE_DPAD_UP && getParentFragment() instanceof BrowseFragment) {
            ((BrowseFragment) getParentFragment()).focusActiveNavigationTab();
        }
        return true;
    }

    private void rememberSortOrigin() {
        sortOriginLocal = catalog.size() > 0 && getSelectedPosition() == 0;
        sortOriginId = sortOriginLocal ? lastLocalCard : lastAccountCard;
    }

    private void focusCatalog(int row, ArrayObjectAdapter adapter, String id) {
        getVerticalGridView().setSelectedPosition(row, holder -> {
            if (getView() != null && openPlaylist == null) restoreCard(row, adapter, id, true);
        });
    }

    public void refreshMode(boolean force) {
        if (getView() == null || shelf == null) return;
        LocalPlaylists.Mode next = LocalPlaylists.Mode.read(requireContext());
        boolean signedIn = YouTubeServiceManager.instance().getSignInService().isSigned();
        if (!force && next == mode && accountSignedIn == signedIn) return;
        modifying = false;
        catalogGeneration++;
        accountSubscription.set(null);
        accountPlayback.set(null);
        if (catalogSubscription != null) catalogSubscription.dispose();
        if (openPlaylist != null && !next.showLocal()) closePlaylist();
        mode = next;
        accountSignedIn = signedIn;
        loadingAccount = false;
        accountFailed = false;
        accountCursor = null;
        accountItems.clear();
        accountGroups.clear();
        localItems = Collections.emptyList();
        renderCatalog();
        long generation = catalogGeneration;
        if (mode.showLocal()) {
            catalogSubscription = LocalPlaylists.get(requireContext()).observePlaylists().subscribe(entries -> {
                if (getView() == null || catalogGeneration != generation) return;
                localItems = entries;
                renderCatalog();
                reconcileOpenPlaylist();
            }, error -> {
                if (getView() != null && catalogGeneration == generation) EdifyPlaylistDialogs.reportError(requireContext());
            });
        }
        if (mode != LocalPlaylists.Mode.LOCAL && signedIn) loadAccount(null);
    }

    static boolean acceptsAccountResult(long expected, long current, LocalPlaylists.Mode mode) {
        return expected == current && mode != null && mode != LocalPlaylists.Mode.LOCAL;
    }

    private void loadAccount(MediaGroup cursor) {
        if (loadingAccount) return;
        loadingAccount = true;
        if (cursor == null) renderCatalog();
        long generation = catalogGeneration;
        com.liskovsoft.mediaserviceinterfaces.ContentService service = YouTubeServiceManager.instance().getContentService();
        Observable<MediaGroup> request = cursor == null ? service.getPlaylistsObserve() : service.continueGroupObserve(cursor);
        String previousKey = cursor == null ? null : cursor.getNextPageKey();
        accountSubscription.set(request.subscribe(group -> {
            if (!isCurrentAccountRequest(generation)) return;
            if (group != null && group.getMediaItems() != null) {
                VideoGroup page = VideoGroup.from(group, null);
                accountGroups.add(page);
                for (Video video : page.getVideos()) {
                    if (EdifyPlaylistCatalog.isBuiltIn(video.playlistId) || EdifyPlaylistCatalog.isBuiltIn(video.channelId)) continue;
                    String id = EdifyPlaylistCatalog.accountIdentity(video);
                    if (id != null && !accountItems.containsKey(id)) accountItems.put(id, video);
                }
            }
            String nextKey = group == null ? null : group.getNextPageKey();
            accountCursor = nextKey == null || nextKey.isEmpty() || nextKey.equals(previousKey) ? null : group;
            renderCatalog();
        }, error -> {
            if (!isCurrentAccountRequest(generation)) return;
            accountCursor = null;
            loadingAccount = false;
            accountFailed = true;
            renderCatalog();
        }, () -> {
            if (!isCurrentAccountRequest(generation)) return;
            loadingAccount = false;
            renderCatalog();
        }));
    }

    private boolean isCurrentAccountRequest(long generation) {
        return getView() != null && acceptsAccountResult(generation, catalogGeneration, mode);
    }

    private void renderCatalog() {
        LocalFavorites.SortOrder order = LocalPlaylists.readSort(requireContext());
        String localIdentity = lastLocalCard;
        String remoteIdentity = lastAccountCard;
        long generation = catalogGeneration;
        List<Card> localCards = new ArrayList<>();
        List<Card> accountCards = new ArrayList<>();
        boolean lastEditableRemoved = modifying && localItems.isEmpty();
        if (lastEditableRemoved) modifying = false;
        boolean hadManagementFocus = modifying && getVerticalGridView().hasFocus() && getSelectedPosition() == 0;
        for (LocalPlaylists.Entry entry : EdifyPlaylistCatalog.localOrder(localItems, order)) {
            localCards.add(new Card(entry, modifying));
        }
        for (Video video : EdifyPlaylistCatalog.accountOrder(new ArrayList<>(accountItems.values()), order)) accountCards.add(new Card(video));
        int count = localCards.size() + accountCards.size();
        if (mode.showLocal()) localCards.add(Card.CREATE);
        boolean localVisible = mode.showLocal();
                modifyButton.setVisibility(localVisible ? View.VISIBLE : View.GONE);
        modifyButton.setEnabled(!localItems.isEmpty());
        modifyButton.setSelected(modifying);
        modifyButton.setContentDescription(getString(modifying ? R.string.edify_gallery_modify_on
                : R.string.edify_gallery_modify_off));
        boolean accountVisible = mode != LocalPlaylists.Mode.LOCAL && !accountCards.isEmpty();
        catalog.setItems(localCards, Card.DIFF);
        account.setItems(accountCards, Card.DIFF);
        ListRow remoteRow = localVisible ? accountRow : accountOnlyRow;
        setCatalogRows(localVisible ? localRow : null, accountVisible ? remoteRow : null);

        String countText = getResources().getQuantityString(R.plurals.edify_gallery_playlist_count, count, count);
        String state = null;
        if (accountFailed) state = getString(R.string.edify_account_playlists_error);
        else if (mode != LocalPlaylists.Mode.LOCAL && !accountSignedIn) state = getString(R.string.msg_signed_users_only);
        else if (mode != LocalPlaylists.Mode.LOCAL && loadingAccount && accountCards.isEmpty()) {
            state = getString(R.string.wait_data_loading);
        } else if (mode != LocalPlaylists.Mode.LOCAL && accountCursor != null) {
            countText = getString(R.string.edify_gallery_loaded_count, countText);
        } else if (mode == LocalPlaylists.Mode.LOCAL && count > 0) {
            state = getString(R.string.edify_gallery_created_by_you);
        }
        catalogStatus.setText(state == null ? countText
                : mode == LocalPlaylists.Mode.ACCOUNT && count == 0 ? state
                : getString(R.string.edify_likes_summary, countText, state));
        ((Button) sortButton).setText(getString(R.string.edify_local_likes_sort_status, getString(sortLabel(order))));
        VerticalGridView grid = getVerticalGridView();
        grid.post(() -> {
            if (getView() == null || openPlaylist != null || generation != catalogGeneration) return;
            if (localVisible) {
                wireShelfSort(0, catalog, true);
                restoreCard(0, catalog, lastEditableRemoved ? Card.CREATE.id : localIdentity,
                        hadManagementFocus || lastEditableRemoved);
            }
            if (accountVisible) {
                int row = localVisible ? 1 : 0;
                wireShelfSort(row, account, false);
                restoreCard(row, account, remoteIdentity, false);
            }
            if ((localVisible || accountVisible) && pendingCatalogEntry) {
                pendingCatalogEntry = false;
                if (sortButton.hasFocus()) requestContentFocus();
            }
        });
    }

    private void reconcileOpenPlaylist() {
        if (openPlaylist == null) return;
        for (LocalPlaylists.Entry entry : localItems) {
            if (entry.id == openPlaylist.id) {
                openPlaylist = entry;
                title.setText(entry.name);
                return;
            }
        }
        closePlaylist();
    }

    private boolean openOriginOptions() {
        if (sortOriginId == null) return false;
        ArrayObjectAdapter source = sortOriginLocal ? catalog : account;
        for (int i = 0; i < source.size(); i++) {
            Card card = (Card) source.get(i);
            if (!sortOriginId.equals(card.id) || card == Card.CREATE || card.editing) continue;
            openCatalogOptions(card);
            return true;
        }
        return false;
    }

    private void openCatalogOptions(Card card) {
        if (card.local != null) showPlaylistMenu(card.local);
        else BrowsePresenter.instance(requireContext()).onVideoItemLongClicked(card.remote);
    }

    private void showSortOptions() {
        AppDialogPresenter dialog = AppDialogPresenter.instance(requireContext());
        LocalFavorites.SortOrder selected = LocalPlaylists.readSort(requireContext());
        List<OptionItem> options = new ArrayList<>();
        for (LocalFavorites.SortOrder order : new LocalFavorites.SortOrder[]{LocalFavorites.SortOrder.ALPHABETICAL,
                LocalFavorites.SortOrder.NEWEST, LocalFavorites.SortOrder.OLDEST}) {
            options.add(UiOptionItem.from(getString(sortLabel(order)), option -> {
                if (!option.isSelected()) return;
                LocalPlaylists.saveSort(requireContext(), order);
                renderCatalog();
            }, selected == order));
        }
        dialog.appendRadioCategory(getString(R.string.edify_local_likes_sort), options);
        dialog.showDialog(() -> {
            if (sortButton != null) sortButton.requestFocus();
        });
    }

    private static int sortLabel(LocalFavorites.SortOrder order) {
        if (order == LocalFavorites.SortOrder.NEWEST) return R.string.edify_local_likes_newest;
        if (order == LocalFavorites.SortOrder.OLDEST) return R.string.edify_local_likes_oldest;
        return R.string.edify_local_likes_alphabetical;
    }

    private void setupTracks(FrameLayout dock) {
        LocalSongRowPresenter rows = new LocalSongRowPresenter(false);
        rows.setOnItemViewLongPressedListener((holder, item) -> showTrackMenu((Video) item));
        trackAdapter = new ArrayObjectAdapter(rows);

        VerticalGridPresenter grid = new VerticalGridPresenter(FocusHighlight.ZOOM_FACTOR_NONE, false) {
            @Override
            protected ViewHolder createGridViewHolder(ViewGroup parent) {
                VerticalGridView view = new VerticalGridView(parent.getContext()) {
                    @Override
                    protected void onMeasure(int widthSpec, int heightSpec) {
                        int inset = LocalLikesFragment.rowSideInset(View.MeasureSpec.getSize(widthSpec));
                        if (getPaddingLeft() != inset || getPaddingTop() != 0) setPadding(inset, 0, inset, 0);
                        super.onMeasure(widthSpec, heightSpec);
                    }

                    @Override
                    public View focusSearch(View focused, int direction) {
                        return direction == View.FOCUS_UP && getSelectedPosition() == 0
                                ? back : super.focusSearch(focused, direction);
                    }
                };
                view.setId(R.id.edify_playlist_tracks_grid);
                view.setColumnWidth(0);
                view.setVerticalSpacing(view.getVerticalSpacing()
                        + getResources().getDimensionPixelSize(R.dimen.edify_local_playlist_extra_track_spacing));
                view.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
                return new ViewHolder(view);
            }
        };
        grid.setNumberOfColumns(1);
        grid.setOnItemViewClickedListener((holder, item, rowHolder, row) -> play(((Video) item).videoId, false));
        VerticalGridPresenter.ViewHolder holder = grid.onCreateViewHolder(dock);
        trackGrid = holder.getGridView();
        trackGrid.setOnKeyInterceptListener(event -> {
            if (event.getKeyCode() != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                int position = trackGrid.getSelectedPosition();
                trackSortOrigin = position >= 0 && position < tracks.size() ? tracks.get(position).videoId : null;
                trackSort.requestFocus();
            }
            return true;
        });
        grid.onBindViewHolder(holder, trackAdapter);
        dock.addView(holder.view);
        back.setNextFocusDownId(R.id.edify_playlist_tracks_grid);
    }

    @Override
    protected boolean onLeadingItemSelected(Object item) {
        if (!(item instanceof Card)) return false;
        Card card = (Card) item;
        boolean local = card.remote == null;
        if (getVerticalGridView() != null) {
            wireShelfSort(local || catalog.size() == 0 ? 0 : 1, local ? catalog : account, local);
        }
        if (local) lastLocalCard = card.id;
        else {
            lastAccountCard = card.id;
            if (getVerticalGridView() != null && getVerticalGridView().hasFocus() && accountCursor != null && account.indexOf(card) >= Math.max(0, account.size() - 4)) {
                getVerticalGridView().post(() -> {
                    if (getView() != null && mode != LocalPlaylists.Mode.LOCAL && accountCursor != null) loadAccount(accountCursor);
                });
            }
        }
        return true;
    }

    @Override
    protected boolean onLeadingItemClicked(Object item) {
        if (!(item instanceof Card)) return false;
        Card card = (Card) item;
        if (card == Card.CREATE) createPlaylist();
        else if (card.local != null) {
            if (!modifying) open(card.local);
        }
        else {
            card.remote.setCatalogContinuation(captureCatalog(null, card.id));
            BrowsePresenter.instance(requireContext()).onVideoItemClicked(card.remote);
        }
        return true;
    }

    private void open(LocalPlaylists.Entry entry) {
        openPlaylist = entry;
        openedCard = entry.id;
        tracksReady = false;
        trackLibrary = null;
        trackSortOrigin = null;
        renderTracks();
        tracks = Collections.emptyList();
        trackAdapter.clear();
        title.setText(entry.name);
        empty.setVisibility(View.GONE);
        shelf.setVisibility(View.GONE);
        details.setVisibility(View.VISIBLE);
        back.requestFocus();
        if (tracksSubscription != null) tracksSubscription.dispose();
        tracksSubscription = LocalPlaylists.get(requireContext())
                .observeTrackLibrary(entry.id, getString(R.string.edify_local_likes_untitled))
                .subscribe(library -> {
                    if (openPlaylist == null || openPlaylist.id != entry.id) return;
                    trackLibrary = library;
                    renderTracks();
                    if (!tracksReady && back.hasFocus() && !tracks.isEmpty()) focusTrack(null, 0);
                    tracksReady = true;
                }, error -> EdifyPlaylistDialogs.reportError(requireContext()));
    }

    private void renderTracks() {
        LocalFavorites.SortOrder order = LocalPlaylists.readTrackSort(requireContext(), openPlaylist.id);
        trackSort.setText(getString(R.string.edify_local_likes_sort_status, getString(sortLabel(order))));
        if (trackLibrary == null) return;
        int previous = trackGrid.getSelectedPosition();
        boolean trackFocused = trackGrid.hasFocus();
        String id = previous >= 0 && previous < tracks.size() ? tracks.get(previous).videoId : null;
        tracks = trackLibrary.songs(order);
        trackAdapter.setItems(tracks, new DiffCallback<Video>() {
            @Override public boolean areItemsTheSame(Video left, Video right) {
                return left.videoId.equals(right.videoId);
            }

            @Override public boolean areContentsTheSame(Video left, Video right) {
                return Objects.equals(left.title, right.title) && Objects.equals(left.author, right.author)
                        && Objects.equals(left.cardImageUrl, right.cardImageUrl) && left.getDurationMs() == right.getDurationMs();
            }
        });
        empty.setVisibility(tracks.isEmpty() ? View.VISIBLE : View.GONE);
        if (trackFocused) focusTrack(id, previous);
    }

    private void focusTrack(String id, int fallback) {
        if (tracks.isEmpty()) {
            trackSort.requestFocus();
            return;
        }
        int position = Math.max(0, Math.min(fallback, tracks.size() - 1));
        for (int i = 0; id != null && i < tracks.size(); i++) {
            if (id.equals(tracks.get(i).videoId)) {
                position = i;
                break;
            }
        }
        LocalPlaylists.Entry owner = openPlaylist;
        trackGrid.setSelectedPosition(position, holder -> {
            if (owner != null && openPlaylist != null && openPlaylist.id == owner.id) holder.itemView.requestFocus();
        });
    }

    private void showTrackSortOptions() {
        if (openPlaylist == null) return;
        long id = openPlaylist.id;
        trackSortOrigin = null;
        LocalFavorites.SortOrder selected = LocalPlaylists.readTrackSort(requireContext(), id);
        List<OptionItem> options = new ArrayList<>();
        for (LocalFavorites.SortOrder order : LocalFavorites.SortOrder.values()) {
            options.add(UiOptionItem.from(getString(sortLabel(order)), option -> {
                if (!option.isSelected() || openPlaylist == null || openPlaylist.id != id) return;
                LocalPlaylists.saveTrackSort(requireContext(), id, order);
                renderTracks();
            }, selected == order));
        }
        AppDialogPresenter dialog = AppDialogPresenter.instance(requireContext());
        dialog.appendRadioCategory(getString(R.string.edify_local_likes_sort), options);
        dialog.showDialog(() -> {
            if (openPlaylist != null && openPlaylist.id == id) trackSort.requestFocus();
        });
    }

    public boolean closePlaylist() {
        if (openPlaylist == null) return false;
        if (tracksSubscription != null) tracksSubscription.dispose();
        openPlaylist = null;
        tracks = Collections.emptyList();
        trackAdapter.clear();
        details.setVisibility(View.GONE);
        shelf.setVisibility(View.VISIBLE);
        if (catalog.size() == 0) sortButton.requestFocus();
        else getVerticalGridView().setSelectedPosition(0, holder ->
                restoreCard(0, catalog, openedCard == null ? null : String.valueOf(openedCard), true));
        return true;
    }

    static boolean hasShelfBelow(boolean local, int accountCount) {
        return local && accountCount > 0;
    }

    static boolean isFinalAccountCard(Object focusedId, String finalId) {
        return finalId != null && finalId.equals(focusedId);
    }

    static boolean isRightmost(int position, int count, boolean rtl) {
        return count > 0 && position == (rtl ? 0 : count - 1);
    }

    private void wireShelfSort(int rowIndex, ArrayObjectAdapter adapter, boolean local) {
        if (!(getRowViewHolder(rowIndex) instanceof ListRowPresenter.ViewHolder)) return;
        HorizontalGridView row = ((ListRowPresenter.ViewHolder) getRowViewHolder(rowIndex)).getGridView();
        row.setOnKeyInterceptListener(event -> {
            int key = event.getKeyCode();
            View focused = row.findFocus();
            EdifyPlaylistGalleryCard tile = galleryTile(focused);
            int control = tile == null ? 0 : tile.managementFocus();
            if (local && control != 0) {
                if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
                        || key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0) return true;
                    if (key == KeyEvent.KEYCODE_DPAD_UP) {
                        if (control == 2) tile.focusGalleryTarget(1);
                        else {
                            rememberSortOrigin();
                            modifyButton.requestFocus();
                        }
                    } else if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                        if (control == 1) tile.focusGalleryTarget(2);
                        else if (account.size() > 0) focusCatalog(1, account, lastAccountCard);
                    } else {
                        boolean right = key == KeyEvent.KEYCODE_DPAD_RIGHT;
                        int delta = right != (row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) ? 1 : -1;
                        int next = row.getSelectedPosition() + delta;
                        if (next >= 0 && next < adapter.size()) {
                            focusControl = control;
                            focusCatalog(rowIndex, adapter, ((Card) adapter.get(next)).id);
                        } else if (right) {
                            rememberSortOrigin();
                            sortButton.requestFocus();
                        }
                    }
                    return true;
                }
            }
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    if (hasShelfBelow(local, account.size())) {
                        focusCatalog(1, account, lastAccountCard);
                    }
                }
                return true;
            }
            if (!local && catalog.size() > 0 && key == KeyEvent.KEYCODE_DPAD_UP) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    focusCatalog(0, catalog, lastLocalCard);
                }
                return true;
            }
            if (key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            int position = row.getSelectedPosition();
            boolean rtl = row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            if (local) {
                if (!isRightmost(position, adapter.size(), rtl)) return false;
            } else {
                position = adapter.size() - 1;
                if (position < 0 || tile == null || !isFinalAccountCard(tile.getTag(), ((Card) adapter.get(position)).id)) return false;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
            if (event.getRepeatCount() != 0) return true;
            sortOriginId = ((Card) adapter.get(position)).id;
            sortOriginLocal = local;
            pendingCatalogEntry = false;
            return sortButton.requestFocus();
        });
    }

    private static EdifyPlaylistGalleryCard galleryTile(View focused) {
        while (focused != null) {
            if (focused instanceof EdifyPlaylistGalleryCard) return (EdifyPlaylistGalleryCard) focused;
            focused = focused.getParent() instanceof View ? (View) focused.getParent() : null;
        }
        return null;
    }

    private void returnFromSort() {
        if (sortOriginId == null) {
            requestContentFocus();
            return;
        }
        boolean local = catalog.size() > 0 && (sortOriginId == null || sortOriginLocal || account.size() == 0);
        ArrayObjectAdapter adapter = local ? catalog : account;
        if (adapter.size() == 0) return;
        int row = local || catalog.size() == 0 ? 0 : 1;
        String id = sortOriginLocal == local ? sortOriginId : null;
        focusCatalog(row, adapter, id);
    }

    private void restoreCard(int rowIndex, ArrayObjectAdapter adapter, String id, boolean focus) {
        if (adapter.size() == 0 || id == null && !focus) return;
        int found = -1;
        for (int i = 0; i < adapter.size(); i++) {
            if (Objects.equals(((Card) adapter.get(i)).id, id)) {
                found = i;
                break;
            }
        }
        if (!(getRowViewHolder(rowIndex) instanceof ListRowPresenter.ViewHolder)) return;
        HorizontalGridView row = ((ListRowPresenter.ViewHolder) getRowViewHolder(rowIndex)).getGridView();
        if (focus) {
            int fallback = Math.min(Math.max(0, row.getSelectedPosition()), adapter.size() - 1);
            if (modifying && adapter == catalog && found < 0 && localItems.size() > 0) {
                fallback = Math.min(fallback, localItems.size() - 1);
            }
            int control = focusControl;
            focusControl = 0;
            row.setSelectedPosition(found >= 0 ? found : id == null ? 0 : fallback, holder -> {
                EdifyPlaylistGalleryCard tile = galleryTile(holder.itemView);
                if (tile != null) tile.focusGalleryTarget(control);
            });
        }
        else if (found >= 0 && row.getSelectedPosition() != found) row.setSelectedPosition(found);
    }

    private void play(String videoId, boolean shuffle) {
        Video start = new LocalPlaybackQueue(tracks, shuffle).start(videoId);
        if (start != null) {
            start.setCatalogContinuation(captureCatalog(openPlaylist.id, null));
            PlaybackPresenter.instance(requireContext()).openVideo(start);
        }
    }

    private void playCollection(LocalPlaylists.Entry entry, boolean shuffle) {
        long id = entry.id;
        PlaylistCatalogContinuation plan = captureCatalog(id, null);
        LocalFavorites.SortOrder order = LocalPlaylists.readTrackSort(requireContext(), id);
        LocalPlaylists.get(requireContext()).observeTrackLibrary(id, getString(R.string.edify_local_likes_untitled))
                .firstOrError().map(library -> library.songs(order)).subscribe(songs -> {
                    if (!isAdded() || getView() == null || songsEmpty(songs)) return;
                    int start = shuffle ? new Random().nextInt(songs.size()) : 0;
                    Video video = new LocalPlaybackQueue(songs, shuffle).start(songs.get(start).videoId);
                    if (video == null) return;
                    video.setCatalogContinuation(plan);
                    if (isResumed()) PlaybackPresenter.instance(requireContext()).openVideo(video);
                    else pendingPlayback = () -> PlaybackPresenter.instance(requireContext()).openVideo(video);
                }, error -> {
                    if (isAdded()) EdifyPlaylistDialogs.reportError(requireContext());
                });
    }

    private PlaylistCatalogContinuation captureCatalog(Long localId, String remoteId) {
        List<PlaylistCatalogContinuation.Entry> entries = new ArrayList<>();
        int start = -1;
        for (int i = 0; i < catalog.size(); i++) {
            Card card = (Card) catalog.get(i);
            if (card.local == null) continue;
            if (localId != null && card.local.id == localId) start = entries.size();
            entries.add(PlaylistCatalogContinuation.Entry.local(card.local.id));
        }
        for (int i = 0; i < account.size(); i++) {
            Card card = (Card) account.get(i);
            if (remoteId != null && remoteId.equals(card.id)) start = entries.size();
            entries.add(PlaylistCatalogContinuation.Entry.account(card.remote));
        }
        Account selected = YouTubeServiceManager.instance().getSignInService().getSelectedAccount();
        return PlaylistCatalogContinuation.start(entries, start,
                selected == null || selected.isEmpty() ? null : selected.getId());
    }

    private boolean songsEmpty(List<Video> songs) {
        if (!songs.isEmpty()) return false;
        com.liskovsoft.sharedutils.helpers.MessageHelpers.showMessage(requireContext(), R.string.edify_local_playlist_empty);
        return true;
    }

    private void showTrackMenu(Video track) {
        if (openPlaylist == null) return;
        long playlistId = openPlaylist.id;
        AppDialogPresenter dialog = AppDialogPresenter.instance(requireContext());
        dialog.appendSingleButton(UiOptionItem.from(getString(R.string.edify_add_to_playlist),
                option -> AppDialogUtil.showAddToPlaylistDialog(requireContext(), track, null)));
        dialog.appendSingleButton(UiOptionItem.from(getString(R.string.edify_local_playlist_remove_track), option -> {
            dialog.closeDialog();
            LocalPlaylists.get(requireContext()).remove(playlistId, track.videoId).subscribe(changed -> {},
                    error -> EdifyPlaylistDialogs.reportError(requireContext()));
        }));
        dialog.showDialog(track.title);
    }

    private void showPlaylistMenu(LocalPlaylists.Entry entry) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(requireContext());
        menuAction(dialog, R.string.edify_playlist_play, () -> playCollection(entry, false));
        menuAction(dialog, R.string.edify_playlist_shuffle, () -> playCollection(entry, true));
        menuAction(dialog, R.string.edify_local_playlists_rename, () -> EdifyPlaylistDialogs.rename(requireContext(), entry));
        menuAction(dialog, R.string.edify_local_playlists_delete, () -> EdifyPlaylistDialogs.delete(requireContext(), entry));
        dialog.showDialog(entry.name);
    }

    private void menuAction(AppDialogPresenter dialog, int label, Runnable action) {
        dialog.appendSingleButton(UiOptionItem.from(getString(label), option -> {
            dialog.closeDialog();
            action.run();
        }));
    }

    @Override
    public void onPause() {
        accountPlayback.set(null);
        super.onPause();
    }

    @Override
    public void onResume() {
        super.onResume();
        Runnable playback = pendingPlayback;
        pendingPlayback = null;
        if (playback != null) playback.run();
    }

    @Override
    public void onDestroyView() {
        pendingPlayback = null;
        pendingCatalogEntry = false;
        modifying = false;
        catalogGeneration++;
        accountSubscription.set(null);
        accountPlayback.set(null);
        accountItems.clear();
        accountGroups.clear();
        mode = null;
        if (catalogSubscription != null) catalogSubscription.dispose();
        if (tracksSubscription != null) tracksSubscription.dispose();
        openPlaylist = null;
        tracks = Collections.emptyList();
        trackGrid = null;
        trackSort = null;
        trackLibrary = null;
        modifyButton = null;
        trackAdapter = null;
        shelf = null;
        details = null;
        back = null;
        title = null;
        empty = null;
        super.onDestroyView();
    }

    private static final class Card {
        static final Card CREATE = new Card();
        static final DiffCallback<Card> DIFF = new DiffCallback<Card>() {
            @Override public boolean areItemsTheSame(Card left, Card right) { return left.id.equals(right.id); }
            @Override public boolean areContentsTheSame(Card left, Card right) {
                if (left == CREATE || right == CREATE) return left == right;
                return left.editing == right.editing && Objects.equals(left.trackCount(), right.trackCount())
                        && Objects.equals(left.video().getTitle(), right.video().getTitle())
                        && Objects.equals(left.video().getCardImageUrl(), right.video().getCardImageUrl());
            }
        };
        final String id;
        final LocalPlaylists.Entry local;
        final Video remote;
        final Video image;
        boolean editing;

        private Card() {
            id = "create";
            local = null;
            remote = null;
            image = null;
        }

        Card(LocalPlaylists.Entry entry, boolean editing) {
            this.editing = editing;
            id = String.valueOf(entry.id);
            local = entry;
            remote = null;
            image = new Video();
            image.title = entry.name;
            image.cardImageUrl = entry.cover;
        }

        Card(Video remote) {
            this.remote = remote;
            id = EdifyPlaylistCatalog.accountIdentity(remote);
            local = null;
            image = remote;
        }

        Integer trackCount() {
            if (local != null) return local.trackCount;
            if (remote != null && remote.playlistInfo != null && remote.playlistInfo.getSize() >= 0) {
                String playlistId = PlaylistCatalogContinuation.Entry.account(remote).remoteId;
                if (playlistId != null && playlistId.equals(remote.playlistInfo.getPlaylistId())) {
                    return remote.playlistInfo.getSize();
                }
            }
            return null;
        }

        Video video() {
            return image;
        }
    }

    private final class CatalogPresenter extends Presenter {
        @Override public Presenter.ViewHolder onCreateViewHolder(ViewGroup parent) {
            return new Presenter.ViewHolder(new EdifyPlaylistGalleryCard(parent.getContext(), () -> shelf == null ? 0 : shelf.getWidth()));
        }

        @Override public void onBindViewHolder(Presenter.ViewHolder holder, Object item) {
            Card card = (Card) item;
            EdifyPlaylistGalleryCard view = (EdifyPlaylistGalleryCard) holder.view;
            view.setTag(card.id);
            if (card == Card.CREATE) {
                view.bindCreation();
                return;
            }
            boolean canPlay = card.local != null || PlaylistCatalogContinuation.Entry.account(card.remote).remoteId != null;
            view.bind(card.video(), card.trackCount(), () -> onLeadingItemClicked(card), canPlay ? () -> {
                        if (card.local != null) playCollection(card.local, false);
                        else playAccountCollection(card);
                    } : null, () -> openCatalogOptions(card));
            if (card.editing) view.setManagement(
                    () -> EdifyPlaylistDialogs.delete(requireContext(), card.local),
                    () -> EdifyPlaylistDialogs.rename(requireContext(), card.local));
        }

        @Override public void onUnbindViewHolder(Presenter.ViewHolder holder) {
            ((EdifyPlaylistGalleryCard) holder.view).clear();
        }
    }

    private void playAccountCollection(Card card) {
        accountPlayback.set(PlaybackPresenter.instance(requireContext()).playVerifiedAccountPlaylist(
                captureCatalog(null, card.id), () -> isResumed() && getView() != null
                        && openPlaylist == null && mode != LocalPlaylists.Mode.LOCAL));
    }
}
