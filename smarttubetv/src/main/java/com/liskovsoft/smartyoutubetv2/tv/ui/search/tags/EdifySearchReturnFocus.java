package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.view.View;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

final class EdifySearchReturnFocus {
    interface Validity {
        boolean isCurrent();
    }

    interface OnLaunch {
        void launched(Video video, int position);
    }

    private EdifySearchReturnFocus() {}

    static void focusInput(View input, Validity current) {
        if (current.isCurrent() && input.isAttachedToWindow() && input.isShown()
                && input.getWidth() > 0 && input.getHeight() > 0) input.requestFocus();
    }
}
