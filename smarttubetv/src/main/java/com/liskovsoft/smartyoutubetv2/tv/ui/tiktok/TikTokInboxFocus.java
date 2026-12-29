package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import java.util.List;

/** Keeps inbox navigation anchored to a post across inserts, removals and playback. */
final class TikTokInboxFocus {
    private String postId;
    private int index;

    void remember(String postId, int index) {
        if (index < 0) return;
        this.postId = postId;
        this.index = index;
    }

    int restore(List<TikTokInbox.Entry> entries) {
        if (entries.isEmpty()) return -1;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id.equals(postId)) return i;
        }
        return Math.min(index, entries.size() - 1);
    }
}
