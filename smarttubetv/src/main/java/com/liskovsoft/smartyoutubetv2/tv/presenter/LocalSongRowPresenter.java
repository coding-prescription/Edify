package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;

public class LocalSongRowPresenter extends LongClickPresenter {
    private final boolean showFavorite;

    public LocalSongRowPresenter() {
        this(true);
    }

    public LocalSongRowPresenter(boolean showFavorite) {
        this.showFavorite = showFavorite;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        View view = LayoutInflater.from(parent.getContext()).inflate(rowLayout(), parent, false);
        return new Row(view);
    }

    protected int rowLayout() {
        return R.layout.edify_local_song_row;
    }

    @Override
    public void onBindViewHolder(ViewHolder viewHolder, Object item) {
        super.onBindViewHolder(viewHolder, item);
        Row row = (Row) viewHolder;
        Video song = (Video) item;
        row.heart.setVisibility(showFavorite ? View.VISIBLE : View.GONE);
        if (showFavorite) {
            row.heart.setTag(song.videoId);
            row.heart.setOnClickListener(v -> BrowsePresenter.instance(v.getContext()).removeLocalLike(song.videoId));
        }
        row.title.setText(song.title);
        row.artist.setText(song.author);
        row.artist.setVisibility(song.author == null ? View.GONE : View.VISIBLE);
        row.duration.setText(song.badge);
        row.duration.setVisibility(song.badge == null ? View.INVISIBLE : View.VISIBLE);
        SavedArtworkLoader.bind(row.thumbnail, song, thumbnailWidthDp(), thumbnailHeightDp());
    }

    protected int thumbnailWidthDp() { return 72; }

    protected int thumbnailHeightDp() { return 40; }

    @Override
    public void onUnbindViewHolder(ViewHolder viewHolder) {
        super.onUnbindViewHolder(viewHolder);
        Row row = (Row) viewHolder;
        row.heart.setTag(null);
        row.heart.setOnClickListener(null);
        SavedArtworkLoader.clear(row.thumbnail);
    }

    private static final class Row extends ViewHolder {
        final ImageView thumbnail;
        final View heart;
        final TextView title;
        final TextView artist;
        final TextView duration;

        Row(View view) {
            super(view);
            heart = view.findViewById(R.id.edify_local_heart);
            thumbnail = view.findViewById(R.id.edify_local_thumbnail);
            title = view.findViewById(R.id.edify_local_title);
            artist = view.findViewById(R.id.edify_local_artist);
            duration = view.findViewById(R.id.edify_local_duration);
        }
    }
}
