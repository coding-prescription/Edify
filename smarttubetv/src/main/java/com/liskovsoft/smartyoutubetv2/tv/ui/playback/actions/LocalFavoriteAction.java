package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import android.graphics.drawable.Drawable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.PlaybackControlsRow.MultiAction;

import com.liskovsoft.smartyoutubetv2.tv.R;

public final class LocalFavoriteAction extends MultiAction {
    public LocalFavoriteAction(Context context) {
        super(R.id.action_thumbs_up);
        setDrawables(new Drawable[]{
                ContextCompat.getDrawable(context, R.drawable.edify_favorite_outline),
                ContextCompat.getDrawable(context, R.drawable.edify_favorite_filled)
        });
        setLabels(new String[]{
                context.getString(R.string.edify_local_likes_add),
                context.getString(R.string.edify_local_likes_remove)
        });
        setIndex(0);
    }
}
