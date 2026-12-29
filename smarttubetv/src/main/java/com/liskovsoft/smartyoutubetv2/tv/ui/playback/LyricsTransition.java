package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/** Interpolate the space above the persistent toggle, including the rows it replaces. */
final class LyricsTransition {
    private final LinearLayout context;
    private final View details, about, lyrics, upcoming;
    private final ViewGroup[] actions;
    private final int gap, rowHeight, nextHeight, nextMargin;
    private ValueAnimator animator;
    private float progress;
    private boolean hasUpcoming;
    private View outgoing;

    LyricsTransition(LinearLayout context, View details, View about, View lyrics, View upcoming, ViewGroup... actions) {
        this.context = context;
        this.details = details;
        this.about = about;
        this.lyrics = lyrics;
        this.upcoming = upcoming;
        this.actions = actions;
        gap = Math.round(12 * context.getResources().getDisplayMetrics().density);
        rowHeight = actions[0].getLayoutParams().height;
        nextHeight = upcoming.getLayoutParams().height;
        nextMargin = params(upcoming).topMargin;
    }

    private static LinearLayout.LayoutParams params(View v) {
        return (LinearLayout.LayoutParams) v.getLayoutParams();
    }

    boolean running() { return animator != null; }

    void finish() {
        if (animator != null) animator.end();
    }

    void change(boolean expand, int available, boolean next, View previousPanel) {
        if (animator != null) {
            ValueAnimator old = animator;
            animator = null;
            old.cancel();
        } else {
            outgoing = previousPanel;
            if (outgoing != null) outgoing.setVisibility(View.VISIBLE);
            hasUpcoming = expand ? upcoming.getVisibility() == View.VISIBLE : next;
        }
        int start = details.getHeight();
        about.setVisibility(View.VISIBLE);
        about.measure(View.MeasureSpec.makeMeasureSpec(details.getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int end = expand ? Math.max(0, available - context.getPaddingTop() - context.getPaddingBottom()
                - context.getChildAt(0).getHeight() - rowHeight - gap) : about.getMeasuredHeight();
        lyrics.setVisibility(View.VISIBLE);
        upcoming.setVisibility(hasUpcoming ? View.VISIBLE : View.GONE);
        for (ViewGroup action : actions) {
            action.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            action.setVisibility(View.VISIBLE);
        }
        context.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
        params(details).weight = 0;
        float from = progress, to = expand ? 1 : 0;
        frame(from, start);
        animator = ValueAnimator.ofFloat(0, 1);
        animator.setDuration(Math.round(330 * Math.abs(to - from)));
        animator.addUpdateListener(a -> {
            float f = a.getAnimatedFraction();
            frame(from + f * (to - from), Math.round(start + f * (end - start)));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (animator != animation) return;
                animator = null;
                frame(to, end);
                context.getLayoutParams().height = expand ? -1 : -2;
                params(details).height = expand ? 0 : -2;
                params(details).weight = expand ? 1 : 0;
                lyrics.setVisibility(expand ? View.VISIBLE : View.GONE);
                about.setVisibility(expand ? View.GONE : View.VISIBLE);
                if (expand) upcoming.setVisibility(View.GONE);
                if (outgoing != null) {
                    outgoing.setVisibility(View.GONE);
                    outgoing.setAlpha(1);
                    outgoing = null;
                }
                about.setAlpha(1);
                for (ViewGroup action : actions) {
                    action.setVisibility(expand ? View.GONE : View.VISIBLE);
                    action.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
                }
                context.requestLayout();
            }
        });
        animator.start();
    }

    private void frame(float f, int height) {
        progress = f;
        params(details).height = height;
        params(details).topMargin = Math.round(f * gap);
        lyrics.setAlpha(Math.max(0, (f - .12f) / .88f));
        float normal = Math.max(0, 1 - 5 * f);
        if (outgoing != null) outgoing.setAlpha(normal);
        about.setAlpha(outgoing == null ? normal : 0);
        upcoming.setAlpha(normal);
        params(upcoming).height = Math.round(nextHeight * (1 - f));
        params(upcoming).topMargin = Math.round(nextMargin * (1 - f));
        for (View action : actions) {
            action.setAlpha(normal);
            params(action).height = Math.round(rowHeight * (1 - f));
        }
        context.requestLayout();
    }
}
