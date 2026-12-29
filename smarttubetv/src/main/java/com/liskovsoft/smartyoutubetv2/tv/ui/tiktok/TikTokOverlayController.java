package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.os.Handler;
import android.os.Looper;
import android.util.SparseBooleanArray;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** Owns only the native chrome and its input. The provider surface is never animated. */
final class TikTokOverlayController {
    static final long IDLE_MS = 4000;
    static final long TRANSITION_MS = 300;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final View park;
    private final View fallback;
    private final ViewGroup[] groups;
    private final int[] descendantModes;
    private final int[] accessibilityModes;
    private final SparseBooleanArray held = new SparseBooleanArray();
    private final SparseBooleanArray consumed = new SparseBooleanArray();
    private final Runnable idle = () -> transition(false);
    private final TikTokContextMotion contextMotion;
    private boolean mini;
    private boolean confirmed;
    private boolean blocked;
    private boolean obscured;
    private boolean visible = true;
    private View previousFocus;

    TikTokOverlayController(View park, View fallback, ViewGroup header, ViewGroup dock, ViewGroup context) {
        this.park = park;
        this.fallback = fallback;
        groups = new ViewGroup[] {header, dock, context};
        contextMotion = new TikTokContextMotion(context);
        descendantModes = new int[groups.length];
        accessibilityModes = new int[groups.length];
        for (int i = 0; i < groups.length; i++) if (groups[i] != null) {
            descendantModes[i] = groups[i].getDescendantFocusability();
            accessibilityModes[i] = groups[i].getImportantForAccessibility();
        }
    }

    void setMini(boolean value) {
        if (mini == value) return;
        mini = value;
        boolean wasConfirmed = confirmed;
        boolean wasBlocked = blocked;
        reset();
        confirmed = wasConfirmed;
        blocked = wasBlocked;
        schedule();
    }

    void confirmedPlayback() {
        if (confirmed) return;
        confirmed = true;
        schedule();
    }

    void setBlocked(boolean value) {
        if (blocked == value) return;
        blocked = value;
        if (blocked) transition(true);
        schedule();
    }

    void windowFocused(boolean value) {
        if (obscured == !value) return;
        obscured = !value;
        if (!value) {
            held.clear();
            consumed.clear();
            transition(true);
        }
        schedule();
    }

    boolean key(KeyEvent event) {
        int key = event.getKeyCode();
        boolean revealKey = isRevealKey(key);
        if (event.getAction() == KeyEvent.ACTION_UP && consumed.get(key)) {
            consumed.delete(key);
            held.delete(key);
            schedule();
            return true;
        }
        if (consumed.get(key)) return true;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (revealKey) held.put(key, true);
            if (!visible && revealKey) {
                consumed.put(key, true);
                transition(true);
                schedule();
                return true;
            }
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            held.delete(key);
        }
        schedule();
        return false;
    }

    void interaction() {
        transition(true);
        schedule();
    }

    void reset() {
        handler.removeCallbacks(idle);
        contextMotion.cancel();
        boolean restore = !visible && park.isFocused();
        confirmed = false;
        blocked = false;
        held.clear();
        consumed.clear();
        visible = true;
        for (int i = 0; i < groups.length; i++) {
            ViewGroup group = groups[i];
            if (group == null) continue;
            group.animate().cancel();
            group.setTranslationX(0);
            group.setTranslationY(0);
            group.setAlpha(1);
            group.setVisibility(View.VISIBLE);
            restoreEligibility(i);
        }
        if (restore) restoreFocus();
        previousFocus = null;
    }

    boolean isVisible() {
        return visible;
    }

    private void schedule() {
        handler.removeCallbacks(idle);
        if (!mini && confirmed && visible && !blocked && !obscured && held.size() == 0) {
            handler.postDelayed(idle, IDLE_MS);
        }
    }

    private void transition(boolean show) {
        if (visible == show) return;
        visible = show;
        if (!show) {
            previousFocus = park.getRootView().findFocus();
            park.requestFocus();
        }
        for (int i = 0; i < groups.length; i++) {
            ViewGroup group = groups[i];
            if (group == null) continue;
            group.animate().cancel();
            boolean wasInvisible = group.getVisibility() != View.VISIBLE;
            float distance = (i == 0 ? -1 : 1) * (group.getHeight() + 32 * group.getResources().getDisplayMetrics().density);
            if (show) {
                group.setVisibility(View.VISIBLE);
                restoreEligibility(i);
            } else {
                group.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
                group.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            if (i == 2) {
                contextMotion.move(show, wasInvisible);
                continue;
            }
            group.animate().translationX(0)
                    .translationY(!show && i != 2 ? distance : 0).alpha(show ? 1 : 0)
                    .setDuration(TRANSITION_MS)
                    .setInterpolator(show ? new DecelerateInterpolator() : new AccelerateInterpolator())
                    .withEndAction(() -> {
                        if (!visible) group.setVisibility(View.INVISIBLE);
                    }).start();
        }
        if (show && park.isFocused()) restoreFocus();
    }

    private void restoreFocus() {
        View target = previousFocus;
        if (!eligible(target) || !target.requestFocus()) fallback.requestFocus();
        previousFocus = null;
    }

    private void restoreEligibility(int i) {
        groups[i].setDescendantFocusability(descendantModes[i]);
        groups[i].setImportantForAccessibility(accessibilityModes[i]);
    }

    private boolean eligible(View view) {
        if (view == null || !view.isAttachedToWindow() || !view.isShown() || !view.isFocusable() || !view.isEnabled()) return false;
        for (View child = view; child != null; child = child.getParent() instanceof View ? (View) child.getParent() : null) {
            for (View group : groups) if (group == child) return true;
        }
        return false;
    }

    private static boolean isRevealKey(int key) {
        return key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT
                || key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
                || key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_BUTTON_A;
    }
}
