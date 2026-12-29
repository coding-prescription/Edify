package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

/** A finite set of recycled positions with room on either side of the carousel anchor. */
final class RecentShelfOrder {
    static final int COPIES = 5;

    private RecentShelfOrder() {}

    static boolean loops(int count, int cardWidth, int spacing, int viewport) {
        return count > 1 && viewport > 0 && count * cardWidth + (count - 1) * spacing >= viewport;
    }

    static int anchor(int logical, int count, boolean loop) {
        return loop ? 2 * count + logical : logical;
    }

    static int next(int position, int step, int count, boolean loop) {
        if (count == 0) return -1;
        int target = position + step;
        if (!loop) return Math.max(0, Math.min(target, count - 1));
        if (target < count || target >= (COPIES - 1) * count) {
            return anchor((target + count) % count, count, true);
        }
        return target;
    }

}
