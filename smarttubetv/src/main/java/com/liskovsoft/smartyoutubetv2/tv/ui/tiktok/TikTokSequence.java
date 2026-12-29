package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class TikTokSequence<T> {
    private final List<T> order = new ArrayList<>();
    private List<T> source = Collections.emptyList();
    private boolean shuffled;
    private int repeat;

    void setSource(List<T> entries, T current) {
        source = new ArrayList<>(entries);
        if (shuffled) {
            order.retainAll(source);
            for (T entry : source) {
                if (!order.contains(entry)) order.add(entry);
            }
        } else {
            rebuild(current);
        }
    }

    void toggleShuffle(T current) {
        shuffled = !shuffled;
        rebuild(current);
    }

    private void rebuild(T current) {
        order.clear();
        order.addAll(source);
        if (shuffled) {
            Collections.shuffle(order);
            if (order.remove(current)) order.add(0, current);
        }
    }

    boolean shuffled() { return shuffled; }
    int repeat() { return repeat; }
    void cycleRepeat() { repeat = (repeat + 1) % 3; }

    T adjacent(T current, int step, boolean completion) {
        int position = order.indexOf(current);
        if (position < 0 || order.isEmpty()) return null;
        if (completion && repeat == 2) return current;
        int next = position + step;
        if (repeat == 1) next = (next + order.size()) % order.size();
        return next >= 0 && next < order.size() ? order.get(next) : null;
    }
}
