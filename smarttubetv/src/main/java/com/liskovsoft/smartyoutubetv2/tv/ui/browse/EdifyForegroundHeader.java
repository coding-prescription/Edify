package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse.NavigateTitleView;

/** Uses the Browse band and controls with foreground-specific focus and navigation callbacks. */
public final class EdifyForegroundHeader extends FrameLayout implements EdifyHorizontalNavigation.Actions {
    private static Integer pendingDestination;
    private static SectionControls.SlotAction pendingSlotAction;
    static SectionControls.SlotAction takeSlotAction() {
        SectionControls.SlotAction result = pendingSlotAction;
        pendingSlotAction = null;
        return result;
    }
    private static boolean explicitEntry;
    static void requestPlaybackEntry() { explicitEntry = true; }
    public static boolean consumePlaybackEntry() {
        boolean result = explicitEntry;
        explicitEntry = false;
        return result;
    }
    private final EdifyNowPlayingButton playing;
    private final EdifySettingsOrb settings;
    private final View profile;
    private final View primary;
    private final Activity activity;
    private final EdifyHorizontalNavigation navigation;

    public EdifyForegroundHeader(Activity activity, View primary) {
        super(activity);
        this.activity = activity;
        this.primary = primary;
        Context context = getContext();
        LayoutInflater inflater = LayoutInflater.from(context);
        NavigateTitleView legacyTitle = (NavigateTitleView) inflater.inflate(R.layout.lb_browse_title, this, false);
        profile = legacyTitle.takeProfileForEdifyHeader();
        addView(legacyTitle, new LayoutParams(0, 0));
        playing = new EdifyNowPlayingButton(context);
        playing.setOnClickListener(v -> enterActiveNavigation());
        settings = new EdifySettingsOrb(context);
        settings.setOnOrbClickedListener(v -> activateNavigation(MediaGroup.TYPE_SETTINGS));
        View strip = inflater.inflate(R.layout.edify_horizontal_navigation, this, false);
        EdifyHeaderBand band = new EdifyHeaderBand(context, strip, playing, settings, profile);
        band.setId(R.id.edify_header_band);
        LayoutParams params = new LayoutParams(-1, -2, Gravity.TOP);
        params.topMargin = getResources().getDimensionPixelSize(R.dimen.edify_navigation_header_gap);
        addView(band, params);
        navigation = new EdifyHorizontalNavigation(inflater, strip, this);
        playing.setOnKeyListener(this::routeSideKey);
        settings.setOnKeyListener(this::routeSideKey);
        profile.setOnKeyListener(this::routeSideKey);
    }

    public void update(Video video, boolean moving) {
        playing.update(video, moving);
    }

    public int entryId() {
        return playing.getId();
    }

    private boolean routeSideKey(View view, int key, KeyEvent event) {
        if (key != KeyEvent.KEYCODE_DPAD_DOWN && key != KeyEvent.KEYCODE_DPAD_UP
                && key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
        if (key == KeyEvent.KEYCODE_DPAD_DOWN) enterActiveNavigation();
        else if (view == playing && key == KeyEvent.KEYCODE_DPAD_RIGHT) navigation.physicalEdge(false).requestFocus();
        else if (view == settings && key == KeyEvent.KEYCODE_DPAD_LEFT) navigation.physicalEdge(true).requestFocus();
        else if (view == settings && key == KeyEvent.KEYCODE_DPAD_RIGHT && profile.isShown()) profile.requestFocus();
        else if (view == profile && key == KeyEvent.KEYCODE_DPAD_LEFT) settings.requestFocus();
        return true;
    }

    @Override public void activateNavigation(int section) {
        pendingDestination = section;
        returnToBrowse();
    }

    private void returnToBrowse() {
        activity.finish();
        ViewManager manager = ViewManager.instance(getContext());
        if (manager.getTopView() != BrowseView.class) manager.startView(BrowseView.class);
    }

    static Integer takeDestination() {
        Integer destination = pendingDestination;
        pendingDestination = null;
        return destination;
    }

    @Override public void focusHeaderEdge(boolean right) {
        View edge = right || !playing.isShown() ? settings : playing;
        edge.requestFocus();
    }

    @Override public void enterActiveNavigation() {
        primary.requestFocus();
    }

    @Override public void focusAboveTabs() {}
    @Override public void onNavigationTabFocused(int section) {}
    @Override public boolean openHorizontalTabMenu(int section) {
        com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter presenter =
                com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter.instance(getContext());
        View anchor = navigation.buttonFor(section);
        return SectionControls.show(navigation, section, presenter.findSectionById(section), action -> {
            pendingSlotAction = action;
            returnToBrowse();
        }, () -> anchor.post(() -> {
            if (!activity.isFinishing() && anchor.isAttachedToWindow()) anchor.requestFocus();
        }));
    }
}
