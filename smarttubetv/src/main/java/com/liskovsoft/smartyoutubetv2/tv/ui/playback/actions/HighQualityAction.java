package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites;
import androidx.leanback.widget.Action;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * An action for displaying a HQ (High Quality) icon.
 */
public class HighQualityAction extends Action {
    public HighQualityAction(Context context) {
        super(R.id.lb_control_high_quality);
        if (LocalFavorites.isEnabled(context)) {
            int size = Math.round(24 * context.getResources().getDisplayMetrics().density);
            Bitmap icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            icon.setDensity(context.getResources().getDisplayMetrics().densityDpi);
            Canvas canvas = new Canvas(icon);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            paint.setColor(Color.WHITE);
            paint.setTextSize(size * .59f);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("EQ", size / 2f, (size - paint.ascent() - paint.descent()) / 2f, paint);
            setIcon(new BitmapDrawable(context.getResources(), icon));
            setLabel1(context.getString(R.string.edify_eq));
            return;
        }
        BitmapDrawable uncoloredDrawable = (BitmapDrawable) ActionHelpers.getStyledDrawable(context,
                R.styleable.lbPlaybackControlsActionIcons_high_quality);

        setIcon(uncoloredDrawable);
        setLabel1(context.getString(
                R.string.playback_settings));
    }
}
