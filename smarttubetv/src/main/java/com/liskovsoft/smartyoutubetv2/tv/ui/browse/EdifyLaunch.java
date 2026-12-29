package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.utils.EdifyStartup;

/** One Browse window. Never holds a frame for a fetch, a timer, or a focus request. */
final class EdifyLaunch implements ViewTreeObserver.OnPreDrawListener {
    interface Navigation { View activeTab(); }

    private final ViewGroup root;
    private final Navigation navigation;
    private boolean laidOut;
    private boolean firstFrame;
    private boolean ready;
    private boolean exiting;
    private boolean deferred;
    private ImageView logo;
    private boolean closed;
    private final Runnable warmHistory = this::warmHistory;
    private final Runnable committed = this::committed;

    static boolean showLogo(boolean requested, boolean restored, boolean playing) {
        return requested && !restored && !playing;
    }

    EdifyLaunch(ViewGroup root, Navigation navigation, boolean show) {
        this.root = root;
        this.navigation = navigation;
        if (show && Build.VERSION.SDK_INT >= 18) {
            logo = new ImageView(root.getContext());
            logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            logo.setFocusable(false);
            logo.setClickable(false);
            logo.animate().setDuration(270);
            logo.setBackgroundColor(0xff111827);
            logo.setImageResource(root.getContext().getApplicationInfo().icon);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        }
        root.getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override public boolean onPreDraw() {
        root.getViewTreeObserver().removeOnPreDrawListener(this);
        if (closed || laidOut) return true;
        laidOut = true;
        EdifyStartup.mark("layout_complete");
        View tab = navigation.activeTab();
        if (tab != null && tab.isShown() && tab.isEnabled() && tab.isFocusable()) {
            View focus = root.findFocus();
            if (focus == null || focus == root || !focus.isShown()) tab.requestFocus();
            checkReady();
        }
        if (logo != null) {
            int w = root.getWidth(), h = root.getHeight();
            // MotherActivity scales density for TV layouts, leaving densityDpi intact.
            int side = Math.round(128f * root.getResources().getDisplayMetrics().densityDpi / 160f);
            int x = Math.max(0, (w - side) / 2), y = Math.max(0, (h - side) / 2);
            logo.setPadding(x, y, x, y);
            logo.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            logo.layout(0, 0, w, h);
            // An overlay participates in neither focus search nor touch dispatch.
            root.getOverlay().add(logo);
            EdifyStartup.mark("logo_visible");
        }
        if (Build.VERSION.SDK_INT >= 29 && root.isHardwareAccelerated()) {
            root.getViewTreeObserver().registerFrameCommitCallback(committed);
        } else {
            root.post(committed);
        }
        return true;
    }

    void checkReady() {
        if (closed || !laidOut || !root.hasWindowFocus()) return;
        View tab = navigation.activeTab();
        boolean available = tab != null && tab.isShown() && tab.isEnabled() && tab.isFocusable();
        if (!ready && available && root.hasFocus()) {
            ready = true;
            EdifyStartup.mark("navigation_ready");
        }
        if (!firstFrame || logo == null || exiting) return;
        // Fail open for an absent/disabled navigation strip or failed focus acquisition.
        if (!ready && available && tab.requestFocus()) {
            ready = true;
            EdifyStartup.mark("navigation_ready");
        }
        if (!ready) EdifyStartup.mark("splash_navigation_unavailable");
        exiting = true;
        EdifyStartup.mark("splash_exit_start");
        logo.animate().alpha(0f).withEndAction(this::removeLogo).start();
    }

    void cancelLogo() {
        if (logo == null) return;
        logo.animate().cancel();
        detachLogo(true);
    }

    private void committed() {
        if (closed || firstFrame) return;
        firstFrame = true;
        EdifyStartup.mark(Build.VERSION.SDK_INT >= 29 && root.isHardwareAccelerated()
                ? "browse_frame_committed" : "browse_post_draw");
        if (logo != null) EdifyStartup.mark(Build.VERSION.SDK_INT >= 29 && root.isHardwareAccelerated()
                ? "logo_frame_committed" : "logo_post_draw");
        checkReady();
        root.post(warmHistory);
    }

    private void warmHistory() {
        if (closed || deferred) return;
        deferred = true;
        EdifyStartup.mark("history_preload_dispatch");
        VideoStateService.preload(root.getContext().getApplicationContext());
    }

    private void removeLogo() {
        detachLogo(false);
    }

    private void detachLogo(boolean cancelled) {
        if (logo == null) return;
        root.getOverlay().remove(logo);
        logo = null;
        EdifyStartup.mark(cancelled ? "logo_cancelled" : "logo_dismissed");
    }

    void close() {
        if (closed) return;
        closed = true;
        ViewTreeObserver observer = root.getViewTreeObserver();
        if (observer.isAlive()) {
            observer.removeOnPreDrawListener(this);
            if (Build.VERSION.SDK_INT >= 29) observer.unregisterFrameCommitCallback(committed);
        }
        root.removeCallbacks(committed);
        root.removeCallbacks(warmHistory);
        cancelLogo();
    }
}
