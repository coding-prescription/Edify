package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.view.View;

import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokDestination;

final class TikTokResumeFocus {
    private boolean pending;
    private boolean preferInbox;

    void arm(boolean preferInbox) {
        this.preferInbox = preferInbox;
        pending = true;
    }

    void cancel() {
        pending = false;
    }

    void restore(boolean resumed, boolean windowFocused, View tab, TikTokDestination destination) {
        if (!pending || !resumed || !windowFocused || tab == null || !tab.isAttachedToWindow()
                || !tab.isShown() || !tab.isLaidOut() || tab.isLayoutRequested()
                || tab.getWidth() == 0 || tab.getHeight() == 0 || !tab.isEnabled() || !tab.isFocusable()) return;
        if ((preferInbox && destination != null && destination.focusFirstInboxItem())
                || tab.hasFocus() || tab.requestFocus() || (tab.isInTouchMode() && tab.requestFocusFromTouch())) {
            pending = false;
        }
    }
}
