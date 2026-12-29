package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.RowHeaderPresenter;

import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.RowPresenter;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.EdifyHomeCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;

public final class EdifyMusicHomeFragment extends VideoRowsFragment {
    private boolean isEdify() {
        return "org.smarttube.beta".equals(requireContext().getPackageName());
    }

    @Override protected LongClickPresenter createCardPresenter() {
        return isEdify() ? new EdifyHomeCardPresenter() : super.createCardPresenter();
    }

    @Override protected boolean useDefaultCardCorners() {
        return !isEdify() && super.useDefaultCardCorners();
    }

    @Override public void onViewCreated(View view, Bundle state) {
        super.onViewCreated(view, state);
        if (isEdify()) getVerticalGridView().setVerticalSpacing(dp(4));
    }

    @Override protected ListRowPresenter createRowPresenter() {
        if (!isEdify()) return super.createRowPresenter();
        ListRowPresenter rows = new ListRowPresenter(FocusHighlight.ZOOM_FACTOR_NONE, false) {
            @Override protected void onRowViewExpanded(RowPresenter.ViewHolder holder, boolean expanded) {
                super.onRowViewExpanded(holder, expanded);
                HorizontalGridView grid = ((ListRowPresenter.ViewHolder) holder).getGridView();
                grid.setHorizontalSpacing(0);
                grid.setPadding(grid.getPaddingLeft(), dp(2), grid.getPaddingRight(), dp(4));
            }
        };
        rows.setHeaderPresenter(new RowHeaderPresenter(R.layout.lb_row_header, false) {
            @Override public Presenter.ViewHolder onCreateViewHolder(ViewGroup parent) {
                Presenter.ViewHolder holder = super.onCreateViewHolder(parent);
                TextView title = holder.view.findViewById(R.id.row_header);
                title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
                title.setTextColor(0xfff6f7fa);
                title.setTextSize(19);
                title.setIncludeFontPadding(false);
                title.setPaddingRelative(title.getPaddingStart() + dp(5), dp(2), title.getPaddingEnd(), dp(5));
                return holder;
            }
        });
        rows.setShadowEnabled(false);
        rows.setSelectEffectEnabled(false);
        return rows;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
