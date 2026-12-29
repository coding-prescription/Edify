package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.DiffCallback;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.Presenter;

import com.liskovsoft.smartyoutubetv2.tv.presenter.SavedArtworkLoader;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.RecentSearchHistory;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.EdifyConfirmationDialog;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.reactivex.disposables.Disposable;

final class EdifyRecentSearchShelf {
    private static final Object CLEAR = new Object();
    private final View input;
    private final LinearLayout root;
    private final HorizontalGridView grid;
    private final RecentSearchPanorama panorama;
    private final TextView status;
    private final ArrayObjectAdapter cards;
    private final RecentSearchHistory history;
    private final Disposable subscription;
    private final int cardWidth;
    private final int spacing;
    private List<Object> logicalItems = new ArrayList<>();
    private boolean loop;
    private boolean closed;
    private int position;
    private long focusRevision;

    EdifyRecentSearchShelf(FrameLayout container, View input, SearchPresenter presenter,
                           EdifySearchReturnFocus.OnLaunch onLaunch) {
        this.input = input;
        root = new LinearLayout(container.getContext());
        root.setId(R.id.edify_recent_search_shelf);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setClipChildren(false); root.setClipToPadding(false);
        container.setClipChildren(false); container.setClipToPadding(false);
        int inset = root.getResources().getDimensionPixelSize(R.dimen.edify_search_input_side_margin);
        root.setPadding(inset, 0, inset, 0);

        addHeading(root, inset, root.getResources().getText(R.string.edify_recent_search_heading));
        status = new TextView(container.getContext());
        status.setTextColor(0xffded3e3);
        root.addView(status);

        grid = new HorizontalGridView(container.getContext());
        panorama = new RecentSearchPanorama(grid);
        cardWidth = root.getResources().getDimensionPixelSize(R.dimen.edify_recent_card_width);
        spacing = root.getResources().getDimensionPixelSize(R.dimen.edify_recent_search_spacing);
        grid.setHorizontalSpacing(spacing);
        centerSelection(grid);
        grid.setItemAnimator(null);
        grid.setOnKeyInterceptListener(this::navigate);
        grid.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft && shouldLoop() != loop) grid.post(this::rebuild);
        });
        cards = new ArrayObjectAdapter(new Presenter() {
            @Override public ViewHolder onCreateViewHolder(ViewGroup parent) {
                View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.edify_recent_search_card, parent, false);
                row.setOnFocusChangeListener(RecentSearchPanorama::focusChanged);
                return new ViewHolder(row);
            }

            @Override public void onBindViewHolder(ViewHolder holder, Object item) {
                Slot slot = (Slot) item;
                item = slot.item;
                View row = holder.view;
                RecentSearchPanorama.reset(row);
                if (row.hasFocus()) RecentSearchPanorama.focusChanged(row, true);
                ((ViewGroup) row).setClipChildren(false);
                TextView title = row.findViewById(R.id.edify_recent_title);
                ImageView thumbnail = row.findViewById(R.id.edify_recent_thumbnail);
                View clear = row.findViewById(R.id.edify_recent_clear_icon);
                boolean isClear = item == CLEAR;
                clear.setVisibility(isClear ? View.VISIBLE : View.GONE);
                thumbnail.setVisibility(isClear ? View.GONE : View.VISIBLE);
                title.setGravity(isClear ? Gravity.CENTER : Gravity.CENTER_VERTICAL | Gravity.START);
                if (isClear) {
                    title.setText(R.string.edify_recent_search_clear);
                    row.setOnClickListener(v -> confirmClear());
                } else {
                    Video video = (Video) item;
                    title.setText(video.getTitle());
                    SavedArtworkLoader.bind(thumbnail, video, 160, 90);
                    row.setOnClickListener(v -> {
                        onLaunch.launched(video, grid.getChildAdapterPosition(v));
                        presenter.onCompactVideoSelected(Video.fromLocalFavorite(
                                video.videoId, video.title, video.author, video.cardImageUrl, video.getDurationMs()));
                    });
                }
                row.setContentDescription(title.getText());
            }

            @Override public void onUnbindViewHolder(ViewHolder holder) {
                RecentSearchPanorama.reset(holder.view);
                holder.view.setOnClickListener(null);
                SavedArtworkLoader.clear(holder.view.findViewById(R.id.edify_recent_thumbnail));
            }
        });
        grid.setAdapter(new ItemBridgeAdapter(cards));
        root.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        container.addView(root, new FrameLayout.LayoutParams(-1, -1));
        history = RecentSearchHistory.get(container.getContext());
        subscription = history.observe(container.getContext().getString(R.string.edify_local_likes_untitled))
                .subscribe(this::render, error -> status.setText(R.string.edify_recent_search_error));
        root.setVisibility(View.GONE);
    }

    static void addHeading(LinearLayout root, int inset, CharSequence title) {
        TextView heading = new TextView(root.getContext());
        heading.setText(title);
        heading.setTextColor(android.graphics.Color.WHITE);
        heading.setTextSize(18);
        heading.setGravity(Gravity.CENTER);
        root.addView(heading);
        View divider = new View(root.getContext());
        divider.setBackgroundColor(0xffeeeeee);
        divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(inset * 5, Math.max(1, inset / 20));
        line.gravity = Gravity.CENTER_HORIZONTAL;
        line.topMargin = inset / 4;
        root.addView(divider, line);
    }

    static void centerSelection(HorizontalGridView grid) {
        grid.setWindowAlignment(HorizontalGridView.WINDOW_ALIGN_NO_EDGE);
        grid.setWindowAlignmentOffset(0);
        grid.setWindowAlignmentOffsetPercent(50);
        grid.setItemAlignmentOffset(0);
        grid.setItemAlignmentOffsetPercent(50);
    }

    private boolean navigate(KeyEvent event) {
        int key = event.getKeyCode();
        if (key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_RIGHT
                && key != KeyEvent.KEYCODE_DPAD_UP) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (key == KeyEvent.KEYCODE_DPAD_UP) {
                focusRevision++;
                input.requestFocus();
            } else if (!logicalItems.isEmpty()) {
                boolean rtl = grid.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                int step = (key == KeyEvent.KEYCODE_DPAD_RIGHT) != rtl ? 1 : -1;
                int next = RecentShelfOrder.next(position, step, logicalItems.size(), loop);
                if (next != position) {
                    boolean smooth = event.getRepeatCount() == 0;
                    if (smooth && next != position + step) grid.setSelectedPosition(next - step);
                    position = next;
                    focusRevision++;
                    if (smooth) grid.setSelectedPositionSmooth(next);
                    else {
                        if (grid.getScrollState() != HorizontalGridView.SCROLL_STATE_IDLE) grid.stopScroll();
                        grid.setSelectedPosition(next);
                    }
                }
            }
        }
        return true;
    }

    private void render(List<Video> videos) {
        String focused = selectedIdentity();
        logicalItems = new ArrayList<>(videos);
        if (!videos.isEmpty()) logicalItems.add(CLEAR);
        rebuild(focused);
        status.setVisibility(videos.isEmpty() ? View.VISIBLE : View.GONE);
        status.setText(R.string.edify_recent_search_empty);
    }

    private boolean shouldLoop() {
        return RecentShelfOrder.loops(logicalItems.size(), cardWidth, spacing,
                grid.getWidth() - grid.getPaddingLeft() - grid.getPaddingRight());
    }

    private void rebuild() {
        if (!closed) rebuild(selectedIdentity());
    }

    private void rebuild(String focused) {
        boolean restore = grid.hasFocus();
        loop = shouldLoop();
        List<Slot> slots = new ArrayList<>();
        int selected = 0;
        for (int i = 0; i < logicalItems.size(); i++) {
            if (Objects.equals(focused, identity(logicalItems.get(i)))) selected = i;
        }
        for (int cycle = 0; cycle < (loop ? RecentShelfOrder.COPIES : 1); cycle++) {
            for (Object item : logicalItems) slots.add(new Slot(cycle, item));
        }
        cards.setItems(slots, Slot.DIFF);
        grid.setVisibility(slots.isEmpty() ? View.GONE : View.VISIBLE);
        if (slots.isEmpty()) {
            focusRevision++;
            position = 0;
            if (restore) input.requestFocus();
        } else {
            select(RecentShelfOrder.anchor(selected, logicalItems.size(), loop), restore);
        }
    }

    private String selectedIdentity() {
        return logicalItems.isEmpty() ? null : identity(logicalItems.get(position % logicalItems.size()));
    }

    private static String identity(Object item) {
        return item == CLEAR ? "" : ((Video) item).videoId;
    }

    private void select(int next, boolean requestFocus) {
        position = next;
        long revision = ++focusRevision;
        if (!requestFocus) {
            grid.setSelectedPosition(next);
            return;
        }
        grid.setSelectedPosition(next, holder -> {
            if (!closed && revision == focusRevision && root.isShown()) holder.itemView.requestFocus();
        });
    }

    private void confirmClear() {
        EdifyConfirmationDialog.show(root.getContext(),
                root.getResources().getString(R.string.edify_recent_search_confirm), null,
                R.string.edify_recent_confirm_clear, () -> history.clear().subscribe(ignored -> {
                    if (!closed && root.isShown()) input.requestFocus();
                }, error -> {
                    if (!closed) {
                        status.setVisibility(View.VISIBLE);
                        status.setText(R.string.edify_recent_search_error);
                    }
                }));
    }

    private static final class Slot {
        private static final DiffCallback<Slot> DIFF = new DiffCallback<Slot>() {
            @Override public boolean areItemsTheSame(Slot left, Slot right) {
                return left.cycle == right.cycle && identity(left.item).equals(identity(right.item));
            }

            @Override public boolean areContentsTheSame(Slot left, Slot right) {
                if (left.item == right.item) return true;
                Video a = (Video) left.item;
                Video b = (Video) right.item;
                return Objects.equals(a.getTitle(), b.getTitle()) && Objects.equals(a.getCardImageUrl(), b.getCardImageUrl());
            }
        };

        final int cycle;
        final Object item;

        Slot(int cycle, Object item) {
            this.cycle = cycle;
            this.item = item;
        }
    }

    void setVisible(boolean visible) {
        root.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    boolean enter() {
        if (!root.isShown() || cards.size() == 0) return false;
        select(Math.max(0, Math.min(position, cards.size() - 1)), true);
        return true;
    }

    void close() {
        closed = true;
        panorama.close();
        subscription.dispose();
    }
}
