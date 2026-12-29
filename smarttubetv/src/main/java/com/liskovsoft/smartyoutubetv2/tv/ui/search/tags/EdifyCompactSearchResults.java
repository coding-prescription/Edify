package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.VerticalGridView;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class EdifyCompactSearchResults {
    private final List<GroupRange> groups = new ArrayList<>();
    private final ArrayObjectAdapter rows;
    private final VerticalGridView grid;
    private final TextView status;
    private boolean active = true;

    EdifyCompactSearchResults(FrameLayout container, View input, SearchPresenter presenter) {
        this(container, input, presenter, (video, position) -> {});
    }

    EdifyCompactSearchResults(FrameLayout container, View input, SearchPresenter presenter,
                              EdifySearchReturnFocus.OnLaunch onLaunch) {
        Context context = container.getContext();
        grid = new VerticalGridView(context) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int inset = Math.round(View.MeasureSpec.getSize(widthSpec) * .05f);
                if (inset != getPaddingLeft() || getPaddingTop() != 0) setPadding(inset, 0, inset, 0);
                super.onMeasure(widthSpec, heightSpec);
            }

            @Override
            public View focusSearch(View focused, int direction) {
                if (direction == View.FOCUS_UP && getSelectedPosition() == 0) return input;
                return super.focusSearch(focused, direction);
            }
        };
        grid.setId(R.id.edify_compact_search_results);
        grid.setColumnWidth(0);
        grid.setNumColumns(1);
        grid.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_BOTH_EDGE);
        grid.setItemAnimator(null);
        grid.setFocusable(false);
        grid.setFocusableInTouchMode(false);
        grid.setVerticalSpacing(context.getResources().getDimensionPixelSize(R.dimen.grid_item_vertical_spacing));

        ResultPresenter cards = new ResultPresenter(presenter, video -> {
            if (!active) return;
            GroupRange range = findRange(video.getGroup());
            if (range == null) return;
            presenter.onVideoItemSelected(video);
            // Compare by reference to distinguish repeated uploads within or across result groups.
            List<Video> videos = range.group.getVideos();
            for (int i = Math.max(0, range.rendered - 4); i < range.rendered; i++) {
                if (videos.get(i) == video) {
                    presenter.onScrollEnd(video);
                    break;
                }
            }
        }, (video, row) -> onLaunch.launched(video, grid.getChildAdapterPosition(row)));
        rows = new ArrayObjectAdapter(cards);
        grid.setAdapter(new ItemBridgeAdapter(rows));
        container.addView(grid, new FrameLayout.LayoutParams(-1, -1));

        status = new TextView(context);
        status.setGravity(Gravity.CENTER);
        status.setVisibility(View.GONE);
        container.addView(status, new FrameLayout.LayoutParams(-1, -1));
    }

    void setVisible(boolean visible) {
        grid.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) status.setVisibility(View.GONE);
    }

    void setActive(boolean active) {
        this.active = active;
    }

    void clear() {
        groups.clear();
        status.setVisibility(View.GONE);
        rows.clear();
    }

    void finish(boolean failed) {
        if (rows.size() != 0) return;
        status.setText(failed ? R.string.edify_search_failed : R.string.nothing_found);
        status.setVisibility(View.VISIBLE);
    }

    boolean isEmpty() {
        return rows.size() == 0;
    }

    void enter() {
        grid.setSelectedPosition(Math.max(0, Math.min(grid.getSelectedPosition(), rows.size() - 1)), holder -> {
            if (holder != null) holder.itemView.requestFocus();
        });
    }

    void update(VideoGroup group) {
        if (group.getAction() == VideoGroup.ACTION_SYNC) {
            for (Video updated : group.getVideos()) {
                for (int i = 0; i < rows.size(); i++) {
                    Video original = (Video) rows.get(i);
                    if (original.equals(updated)) {
                        original.sync(updated);
                        rows.notifyArrayItemRangeChanged(i, 1);
                    }
                }
            }
            return;
        }
        if (group.isEmpty()) return;

        GroupRange range = findRange(group);
        if (range == null) {
            range = new GroupRange(group);
            groups.add(range);
        }
        int position = 0;
        for (GroupRange previous : groups) {
            if (previous == range) break;
            position += previous.rendered;
        }
        List<Video> videos = group.getVideos();
        if (range.rendered < videos.size()) {
            status.setVisibility(View.GONE);
            rows.addAll(position + range.rendered, videos.subList(range.rendered, videos.size()));
            range.rendered = videos.size();
        }
    }

    private GroupRange findRange(VideoGroup group) {
        for (GroupRange range : groups) {
            if (range.group == group) return range;
        }
        return null;
    }

    private static final class GroupRange {
        final VideoGroup group;
        int rendered;

        GroupRange(VideoGroup group) {
            this.group = group;
        }
    }

    private interface ResultLaunch {
        void launched(Video video, View row);
    }

    private interface Selection {
        void selected(Video video);
    }

    private static final class ResultPresenter extends LongClickPresenter {
        private final SearchPresenter presenter;
        private final Selection selection;

        private final ResultLaunch onLaunch;

        ResultPresenter(SearchPresenter presenter, Selection selection,
                        ResultLaunch onLaunch) {
            this.onLaunch = onLaunch;
            this.presenter = presenter;
            this.selection = selection;
            setOnItemViewLongPressedListener((holder, item) -> presenter.onVideoItemLongClicked((Video) item));
        }

        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent) {
            return new ViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.edify_search_result_row, parent, false));
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, Object item) {
            super.onBindViewHolder(holder, item);
            Video video = (Video) item;
            View row = holder.view;
            ((TextView) row.findViewById(R.id.edify_local_title)).setText(video.getTitle());
            ((TextView) row.findViewById(R.id.edify_local_artist)).setText(video.getAuthor());
            TextView trailing = row.findViewById(R.id.edify_local_duration);
            if (hasChannelLabel(video)) trailing.setText(com.liskovsoft.smartyoutubetv2.common.R.string.content_type_channel);
            else trailing.setText(duration(video.getDurationMs(), video.badge));
            Glide.with(row).load(video.getCardImageUrl()).placeholder(R.drawable.card_placeholder)
                    .error(R.drawable.card_placeholder).centerCrop().into((ImageView) row.findViewById(R.id.edify_local_thumbnail));
            row.setTag(video);
            row.setOnClickListener(v -> {
                onLaunch.launched(video, v);
                presenter.onCompactVideoSelected(video);
            });
            row.setOnFocusChangeListener((v, focused) -> {
                if (focused) v.post(() -> {
                    if (v.hasFocus() && v.getTag() == video) selection.selected(video);
                });
            });
        }

        @Override
        public void onUnbindViewHolder(ViewHolder holder) {
            super.onUnbindViewHolder(holder);
            holder.view.setTag(null);
            holder.view.setOnFocusChangeListener(null);
            holder.view.setOnClickListener(null);
            Glide.with(holder.view.getContext().getApplicationContext())
                    .clear((ImageView) holder.view.findViewById(R.id.edify_local_thumbnail));
        }
    }

    static boolean hasChannelLabel(Video result) {
        return result.itemType == MediaItem.TYPE_CHANNEL;
    }

    static String duration(long millis, String badge) {
        if (millis <= 0) return badge != null && badge.matches("[0-9]+(?::[0-9]{2}){1,2}") ? badge : null;
        long seconds = millis / 1000;
        if (seconds >= 3600) return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
