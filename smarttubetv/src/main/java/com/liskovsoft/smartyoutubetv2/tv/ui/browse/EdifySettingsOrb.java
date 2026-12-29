package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import android.graphics.Color;

import androidx.core.content.ContextCompat;
import androidx.leanback.widget.SearchOrbView;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** Edify's Settings PageRow entry, styled like the neighboring Profile orb. */
final class EdifySettingsOrb extends SearchOrbView {
    EdifySettingsOrb(Context context) {
        super(context);
        setId(R.id.edify_settings_utility);
        setContentDescription(context.getString(R.string.header_settings));
        setOrbIcon(ContextCompat.getDrawable(context, R.drawable.edify_tab_settings));
        updateColors();
    }

    @Override
    public void setSelected(boolean selected) {
        if (isSelected() == selected) return;
        super.setSelected(selected);
        updateColors();
    }

    private void updateColors() {
        Context context = getContext();
        int color = ContextCompat.getColor(context, isSelected() ? R.color.edify_selection_purple : R.color.orb_color);
        int bright = isSelected() ? color : ContextCompat.getColor(context, R.color.orb_bright_color);
        setOrbColors(new Colors(color, bright, Color.WHITE));
    }
}
