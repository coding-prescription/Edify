package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/** Sizes native overlays independently of the full, provider-owned video viewport. */
final class TikTokPlayerLayout extends FrameLayout {
    private View dock;
    private View contextPanel;
    private View video;
    private View miniBody;
    private View miniViewport;

    TikTokPlayerLayout(Context context) {
        super(context);
        setFocusableInTouchMode(true);
    }

    void setOverlays(View dock, View contextPanel) {
        this.dock = dock;
        this.contextPanel = contextPanel;
    }

    void setMiniViewport(View video, View body, View placeholder) {
        this.video = video;
        miniBody = body;
        miniViewport = placeholder;
        requestLayout();
    }

    static int dockWidth(int width) {
        return Math.round(width * .86f);
    }

    static int contextWidth(int width, int maximum) {
        return Math.min(Math.round(width * .35f), maximum);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (miniBody != null) {
            miniBody.measure(widthSpec, heightSpec);
            LayoutParams params = (LayoutParams) video.getLayoutParams();
            params.width = miniViewport.getMeasuredWidth();
            params.height = miniViewport.getMeasuredHeight();
            params.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            params.leftMargin = miniBody.getPaddingLeft();
            params.topMargin = miniBody.getPaddingTop();
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        if (video != null) {
            LayoutParams params = (LayoutParams) video.getLayoutParams();
            params.width = params.height = -1;
            params.leftMargin = params.topMargin = 0;
            params.gravity = android.view.Gravity.CENTER;
        }
        if (dock != null) dock.getLayoutParams().width = dockWidth(width);
        if (contextPanel != null) {
            int maximum = Math.round(400 * getResources().getDisplayMetrics().density);
            contextPanel.getLayoutParams().width = contextWidth(width, maximum);
        }
        super.onMeasure(widthSpec, heightSpec);
        if (dock != null && contextPanel != null) {
            LayoutParams dockPosition = (LayoutParams) dock.getLayoutParams();
            LayoutParams contextPosition = (LayoutParams) contextPanel.getLayoutParams();
            int gap = Math.round(8 * getResources().getDisplayMetrics().density);
            int available = Math.max(0, getMeasuredHeight() - dock.getMeasuredHeight()
                    - dockPosition.bottomMargin - contextPosition.topMargin - gap);
            if (contextPanel.getMeasuredHeight() > available) {
                contextPanel.measure(MeasureSpec.makeMeasureSpec(contextPosition.width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST));
            }
        }
    }
}
