package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.utils.EdifyConfirmationDialog;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.EdifySpeedGesture;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TikTokDestination extends FrameLayout {
    private static TikTokDestination audible;
    private final TikTokInbox inbox;
    private final TikTokLoopPreferences loops;
    private final Runnable pauseYouTube;
    private final Runnable focusTab;
    private final Runnable observer = this::refreshInbox;
    private final TikTokSequence<String> sequence = new TikTokSequence<>();
    private final List<TikTokInbox.Entry> entries = new ArrayList<>();
    private final LinearLayout page;
    private TikTokInboxPanel inboxPanel;
    private final Handler receiverStatusHandler = new Handler(Looper.getMainLooper());
    private final Runnable receiverStatusPoll = this::pollReceiverStatus;
    private int tabId = View.NO_ID;
    private boolean active;
    private boolean inboxOpen = true;
    private TikTokInbox.Entry current;
    private TikTokEmbed embed;
    private int generation;
    private FrameLayout video;
    private Button play;
    private Button provider;
    private Button previous;
    private Button next;
    private Button shuffle;
    private Button repeat;
    private LinearLayout upNextCard;
    private TextView upNext;
    private TikTokUpNextArtwork upNextArtwork;
    private Button loopEditorButton;
    private EdifySpeedGesture loopGesture;
    private TextView creator;
    private TextView caption;
    private TextView status;
    private TextView elapsedLabel;
    private TextView remainingLabel;
    private TextView upNextHeading;
    private View upNextDivider;
    private ViewGroup header;
    private FrameLayout.LayoutParams contextPosition;
    private View contextOverlay;
    private TikTokOverlayController overlays;
    private boolean explicitPause;
    private boolean consumeTouch;
    private boolean touchHeld;
    private int headerInset;
    private boolean mini;
    private Button miniToggle;
    private final SharedPreferences layoutPreferences;
    private SeekBar progress;
    private double duration;
    private double elapsed;
    private double preview = -1;
    private boolean playing;
    private boolean buffering;
    private boolean restarting;
    private boolean ready;
    private TikTokPlaybackAttempt.Issue playbackIssue;
    private boolean startedPlayback;
    private Dialog loopDialog;
    private double loopEndpoint;

    public static boolean replacesPlaylists(Context context) {
        return navigationPreferences(context).getBoolean("tiktoks_replace_playlists", false);
    }

    public static void replacePlaylists(Context context, boolean enabled) {
        navigationPreferences(context).edit().putBoolean("tiktoks_replace_playlists", enabled).apply();
    }

    private static SharedPreferences navigationPreferences(Context context) {
        return context.getSharedPreferences("edify_horizontal_navigation", Context.MODE_PRIVATE);
    }

    public static void yieldToYouTube() {
        if (audible != null) audible.showInbox(true);
    }

    public TikTokDestination(Context context, Runnable pauseYouTube, Runnable focusTab) {
        super(context);
        loops = new TikTokLoopPreferences(context);
        layoutPreferences = context.getSharedPreferences("edify_tiktok_presentation", Context.MODE_PRIVATE);
        mini = layoutPreferences.getBoolean("mini_player", false);
        this.pauseYouTube = pauseYouTube;
        this.focusTab = focusTab;
        inbox = TikTokInbox.get(context);
        page = column();
        page.setPadding(dp(40), dp(8), dp(40), dp(16));
        addView(page, new FrameLayout.LayoutParams(-1, -1));
        setVisibility(GONE);
    }

    public void setTabId(int id) {
        tabId = id;
    }

    public void setHeaderOverlay(ViewGroup header) {
        this.header = header;
    }

    public boolean isImmersivePlayer() {
        return !inboxOpen && !mini;
    }

    public void setHeaderInset(int inset) {
        headerInset = inset;
        if (isImmersivePlayer() && contextOverlay != null && contextPosition.topMargin != inset + dp(7)) {
            contextPosition.topMargin = inset + dp(7);
            contextOverlay.requestLayout();
        }
    }

    public boolean handleImmersiveKey(KeyEvent event) {
        return active && !inboxOpen && overlays != null && overlays.key(event);
    }

    public void revealNativeControls() {
        if (overlays != null) overlays.interaction();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (overlays != null) overlays.windowFocused(focused);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (overlays != null && action == MotionEvent.ACTION_DOWN) {
            touchHeld = true;
            consumeTouch = !overlays.isVisible();
            overlays.interaction();
            refreshOverlayHold();
        }
        boolean handled = consumeTouch || super.dispatchTouchEvent(event);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || (action == MotionEvent.ACTION_DOWN && !handled)) {
            touchHeld = false;
            consumeTouch = false;
            refreshOverlayHold();
        }
        return handled;
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (overlays != null && !overlays.isVisible()) return true;
        return super.dispatchGenericMotionEvent(event);
    }

    private void refreshOverlayHold() {
        if (overlays != null) overlays.setBlocked(explicitPause || touchHeld || preview >= 0 || loopDialog != null
                || playbackIssue != null);
    }

    public void show() {
        if (active) return;
        active = true;
        setVisibility(VISIBLE);
        inbox.observe(observer);
        showInbox(false);
        refreshInbox();
    }

    public void hide() {
        if (!active) return;
        active = false;
        inbox.unobserve(observer);
        receiverStatusHandler.removeCallbacks(receiverStatusPoll);
        stopEmbed();
        if (loopGesture != null) loopGesture.cancel();
        if (upNextArtwork != null) upNextArtwork.bind(null);
        current = null;
        setVisibility(GONE);
    }

    public void suspend() {
        if (embed != null || !inboxOpen) showInbox(false);
    }

    public void enter() {
        if (!active) return;
        if (inboxOpen && inboxPanel != null) inboxPanel.focusInbox();
        else if (play != null) play.requestFocus();
    }

    public boolean onBack() {
        if (!active) return false;
        if (embed != null && embed.leaveProvider()) {
            play.requestFocus();
            return true;
        }
        if (!inboxOpen && preview >= 0 && embed != null) {
            preview = -1;
            updateTime();
            return true;
        }
        if (!inboxOpen) {
            showInbox(true);
            return true;
        }
        if (hasFocus()) {
            focusTab.run();
            return true;
        }
        return false;
    }

    public boolean focusFirstInboxItem() {
        return active && inboxOpen && inboxPanel != null && inboxPanel.focusFirstItem();
    }

    public void showInbox(boolean focus) {
        if (inboxPanel == null) {
            inboxPanel = new TikTokInboxPanel(getContext(), entries, this::shareSetup, focusTab,
                    this::open, this::confirmRemove);
        }
        if (current != null) inboxPanel.remember(current.id);
        stopEmbed();
        inboxOpen = true;
        // Browse owns the continuous full-screen backdrop, including navigation.
        setBackground(null);
        current = null;
        page.setPadding(dp(40), dp(8), dp(40), dp(16));
        if (inboxPanel.getParent() != page) {
            clearPage();
            page.addView(inboxPanel, new LinearLayout.LayoutParams(-1, -1));
        }
        inboxPanel.dataChanged(false);
        pollReceiverStatus();
        if (focus) enter();
    }

    private void pollReceiverStatus() {
        receiverStatusHandler.removeCallbacks(receiverStatusPoll);
        if (!active || !inboxOpen || inboxPanel == null) return;
        inboxPanel.showReceiverStatus(TikTokReceiver.get(getContext()).status());
        receiverStatusHandler.postDelayed(receiverStatusPoll, 1000);
    }

    private void refreshInbox() {
        inbox.load(loaded -> {
            if (!active) return;
            if (loaded == null) {
                if (inboxOpen && inboxPanel != null) inboxPanel.dataChanged(true);
                return;
            }
            if (inboxPanel != null) {
                if (inboxOpen) inboxPanel.rememberFocusedRow();
                else if (current != null) inboxPanel.remember(current.id);
            }
            entries.clear();
            entries.addAll(loaded);
            List<String> ids = new ArrayList<>();
            for (TikTokInbox.Entry entry : entries) ids.add(entry.id);
            sequence.setSource(ids, current == null ? null : current.id);
            if (inboxOpen) inboxPanel.dataChanged(false);
            else if (find(current.id) == null) showInbox(true);
            else {
                current = find(current.id);
                updateTransport();
            }
        });
    }

    private void open(TikTokInbox.Entry entry) {
        if (!active) return;
        stopEmbed();
        current = entry;
        inboxOpen = false;
        setBackground(null);
        receiverStatusHandler.removeCallbacks(receiverStatusPoll);
        clearPage();
        buildPlayer();
        play.requestFocus();
        beginPlayback();
    }

    private void buildPlayer() {
        page.setPadding(0, 0, 0, 0);
        TikTokPlayerLayout stage = new TikTokPlayerLayout(getContext());
        page.addView(stage, new LinearLayout.LayoutParams(-1, -1));
        video = new FrameLayout(getContext());
        video.setForeground(getContext().getDrawable(R.drawable.edify_tiktok_frame));
        stage.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        LinearLayout dock = new LinearLayout(getContext());
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(dp(16), dp(7), dp(16), dp(7));
        dock.setBackgroundResource(R.drawable.edify_tiktok_dock);
        FrameLayout.LayoutParams dockPosition = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dockPosition.bottomMargin = dp(12);
        stage.addView(dock, dockPosition);

        LinearLayout summary = column();
        summary.setPadding(0, 0, dp(15), 0);
        dock.addView(summary, new LinearLayout.LayoutParams(0, -2, 34));
        caption = text(current.title(), 17);
        caption.setSingleLine(true);
        caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        summary.addView(caption);
        status = text("Loading TikTok…", 13);
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        summary.addView(status);

        LinearLayout controls = column();
        dock.addView(controls, new LinearLayout.LayoutParams(0, -2, 66));
        LinearLayout timelineRow = new LinearLayout(getContext());
        timelineRow.setGravity(Gravity.CENTER_VERTICAL);
        controls.addView(timelineRow);
        elapsedLabel = text("–:––", 13);
        timelineRow.addView(elapsedLabel);
        progress = new SeekBar(getContext());
        progress.setMax(1000);
        LayerDrawable track = new LayerDrawable(new Drawable[] {
                new TikTokProgressFill(getContext(), false), new TikTokProgressFill(getContext(), true)});
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        progress.setProgressDrawable(track);
        progress.setProgressTintList(null);
        progress.setProgressBackgroundTintList(null);
        progress.setThumb(getContext().getDrawable(R.drawable.edify_tiktok_thumb));
        progress.setThumbTintList(null);
        progress.setThumbOffset(dp(6));
        enableControl(progress, false);
        progress.setContentDescription("Playback position");
        progress.setOnKeyListener((view, key, event) -> seekKey(key, event));
        timelineRow.addView(progress, new LinearLayout.LayoutParams(0, dp(27), 1));
        remainingLabel = text("−–:––", 13);
        timelineRow.addView(remainingLabel);

        LinearLayout transport = new LinearLayout(getContext());
        controls.addView(transport);
        miniToggle = button("", () -> {});
        shuffle = button("Shuffle", () -> {
            sequence.toggleShuffle(current.id);
            updateTransport();
        });
        previous = button("Previous", () -> move(-1));
        play = button("Play", this::togglePlayback);
        next = button("Next", () -> move(1));
        repeat = button("Repeat", () -> {
            sequence.cycleRepeat();
            updateTransport();
        });
        for (Button control : new Button[] {miniToggle, shuffle, previous, play, next, repeat}) {
            control.setBackground(new TikTokGlass(getContext(), control == play));
            transport.addView(control, new LinearLayout.LayoutParams(0, dp(42), 1));
        }
        labelTransport(previous, "Previous", com.google.android.exoplayer2.ui.R.drawable.exo_icon_previous);
        labelTransport(next, "Next", com.google.android.exoplayer2.ui.R.drawable.exo_icon_next);
        labelPlay("Play");
        progress.setId(View.generateViewId());
        play.setId(View.generateViewId());
        progress.setNextFocusDownId(play.getId());
        progress.setNextFocusUpId(tabId);
        for (int i = 0; i < transport.getChildCount(); i++) {
            transport.getChildAt(i).setNextFocusUpId(progress.getId());
        }

        LinearLayout context = column();
        context.setPadding(dp(12), dp(8), dp(12), dp(8));
        context.setBackgroundResource(R.drawable.edify_tiktok_context);
        contextPosition = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        contextPosition.setMarginEnd(dp(20));
        contextPosition.topMargin = headerInset + dp(7);
        ScrollView contextWindow = new ScrollView(getContext());
        contextWindow.setFocusable(false);
        contextWindow.setVerticalScrollBarEnabled(false);
        contextWindow.addView(context, new FrameLayout.LayoutParams(-1, -2));
        contextOverlay = contextWindow;
        stage.addView(contextWindow, contextPosition);
        stage.setOverlays(dock, contextWindow);
        TextView heading = text("Now Playing Context", 17);
        heading.setTypeface(null, Typeface.BOLD);
        context.addView(heading);
        creator = text(current.attribution(), 14);
        creator.setMaxLines(2);
        LinearLayout.LayoutParams creatorParams = new LinearLayout.LayoutParams(-1, -2);
        creatorParams.topMargin = dp(5);
        context.addView(creator, creatorParams);

        upNextCard = new LinearLayout(getContext());
        upNextCard.setGravity(Gravity.CENTER_VERTICAL);
        upNextCard.setPadding(dp(6), dp(6), dp(8), dp(6));
        upNextCard.setBackgroundResource(R.drawable.edify_tiktok_action);
        upNextCard.setFocusable(true);
        upNextCard.setOnClickListener(view -> playUpcoming());
        ImageView thumbnail = new ImageView(getContext());
        thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbnail.setBackgroundResource(R.drawable.edify_catalog_surface);
        thumbnail.setClipToOutline(true);
        thumbnail.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        thumbnail.setVisibility(GONE);
        upNextArtwork = new TikTokUpNextArtwork(thumbnail, dp(50), dp(52));
        upNextCard.addView(thumbnail, new LinearLayout.LayoutParams(dp(50), dp(52)));
        upNext = text("", 13);
        upNext.setMaxLines(2);
        upNext.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nextTitle = new LinearLayout.LayoutParams(0, -2, 1);

        upNextCard.addView(upNext, nextTitle);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.topMargin = dp(8);
        cardParams.bottomMargin = dp(5);

        LinearLayout actions = new LinearLayout(getContext());
        context.addView(actions);
        Button inboxButton = contextAction("Inbox", R.drawable.edify_tiktok_back, () -> showInbox(true));
        Button removeButton = contextAction("Remove", R.drawable.edify_tiktok_remove, () -> confirmRemove(current));
        loopEditorButton = contextAction("Loop Editor", 0, () -> {
            if (loops.isEnabled(current.id)) openLoopEditor();
        });
        loopGesture = new EdifySpeedGesture(loopEditorButton, this::toggleLoopEndpoint);
        for (Button action : new Button[] {inboxButton, loopEditorButton, removeButton}) {
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, dp(42), 1);
            actionParams.setMarginEnd(dp(3));
            actions.addView(action, actionParams);
        }
        provider = button("Use embedded controls", this::enterEmbeddedPlay);
        context.addView(provider);
        upNextDivider = new View(getContext());
        upNextDivider.setBackgroundColor(0x38dde6f3);
        LinearLayout.LayoutParams divider = new LinearLayout.LayoutParams(-1, dp(1));
        divider.topMargin = dp(6);
        divider.bottomMargin = dp(6);
        context.addView(upNextDivider, divider);
        upNextHeading = text("Up Next", 13);
        upNextHeading.setTypeface(null, Typeface.BOLD);
        context.addView(upNextHeading);
        context.addView(upNextCard, cardParams);
        overlays = new TikTokOverlayController(stage, play, header, dock, contextWindow);
        overlays.windowFocused(hasWindowFocus());
        LinearLayout miniBody = new LinearLayout(getContext());
        miniBody.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        miniBody.setPadding(dp(40), dp(8), dp(40), dp(16));
        LinearLayout miniColumn = column();
        miniBody.addView(miniColumn, new LinearLayout.LayoutParams(0, -1, 3));
        View miniViewport = new View(getContext());
        LinearLayout.LayoutParams viewportPosition = new LinearLayout.LayoutParams(-1, 0, 1);
        viewportPosition.bottomMargin = dp(6);
        miniColumn.addView(miniViewport, viewportPosition);
        LinearLayout miniTimes = new LinearLayout(getContext());
        LinearLayout.LayoutParams miniContextPosition = new LinearLayout.LayoutParams(0, -2, 2);
        miniContextPosition.setMarginStart(dp(14));

        Runnable apply = () -> {
            overlays.setMini(mini);
            status.setSingleLine(!mini);
            status.setEllipsize(mini ? null : android.text.TextUtils.TruncateAt.END);
            if (mini) {
                // Only native chrome is reparented. The video container remains attached to stage.
                stage.removeView(dock);
                stage.addView(miniBody, new FrameLayout.LayoutParams(-1, -1));
                moveView(summary, miniColumn, new LinearLayout.LayoutParams(-1, -2));
                summary.setPadding(0, 0, 0, 0);
                moveView(progress, miniColumn, new LinearLayout.LayoutParams(-1, dp(27)));
                moveView(elapsedLabel, miniTimes, new LinearLayout.LayoutParams(0, -2, 1));
                moveView(remainingLabel, miniTimes, new LinearLayout.LayoutParams(-2, -2));
                moveView(miniTimes, miniColumn, new LinearLayout.LayoutParams(-1, -2));
                moveView(transport, miniColumn, new LinearLayout.LayoutParams(-1, -2));
                moveView(contextWindow, miniBody, miniContextPosition);
                moveViewAt(upNextCard, context, cardParams, 2);
                video.setBackgroundResource(R.drawable.edify_catalog_surface);
                stage.setMiniViewport(video, miniBody, miniViewport);
            } else {
                moveViewAt(summary, dock, new LinearLayout.LayoutParams(0, -2, 34), 0);
                summary.setPadding(0, 0, dp(15), 0);
                moveView(elapsedLabel, timelineRow, new LinearLayout.LayoutParams(-2, -2));
                moveView(progress, timelineRow, new LinearLayout.LayoutParams(0, dp(27), 1));
                moveView(remainingLabel, timelineRow, new LinearLayout.LayoutParams(-2, -2));
                moveView(transport, controls, new LinearLayout.LayoutParams(-1, -2));
                stage.removeView(miniBody);
                if (dock.getParent() == null) stage.addView(dock, dockPosition);
                contextPosition.topMargin = headerInset + dp(7);
                moveView(contextWindow, stage, contextPosition);
                moveView(upNextCard, context, cardParams);
                video.setBackground(null);
                stage.setMiniViewport(video, null, null);
            }
            miniToggle.setSelected(mini);
            ((TikTokGlass) miniToggle.getBackground()).setBlue(mini);
            labelTransport(miniToggle, mini ? "Mini Player on · Switch to immersive"
                    : "Immersive · Switch to Mini Player", R.drawable.edify_tiktok_mini);
            updateUpNextPresentation();
        };
        miniToggle.setOnClickListener(view -> {
            mini = !mini;
            layoutPreferences.edit().putBoolean("mini_player", mini).apply();
            apply.run();
            miniToggle.requestFocus();
        });
        if (mini) apply.run();
        else labelTransport(miniToggle, "Immersive · Switch to Mini Player", R.drawable.edify_tiktok_mini);
        updateTransport();
    }

    private static void enableControl(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setFocusable(enabled);
        view.setAlpha(enabled ? 1f : .45f);
    }

    private void updateTransport() {
        caption.setText(current.title());
        creator.setText(current.attribution());
        TikTokInbox.Entry upcoming = find(sequence.adjacent(current.id, 1, true));
        boolean hasUpcoming = upcoming != null && !current.id.equals(upcoming.id);
        upNextCard.setVisibility(hasUpcoming ? VISIBLE : GONE);
        updateUpNextPresentation();
        upNextArtwork.bind(hasUpcoming ? upcoming : null);
        if (hasUpcoming) {
            upNext.setText(upcoming.title());
            upNextCard.setContentDescription("Play next · " + upcoming.title());
        }
        enableControl(previous, sequence.adjacent(current.id, -1, false) != null);
        enableControl(next, sequence.adjacent(current.id, 1, false) != null);
        shuffle.setSelected(sequence.shuffled());
        labelTransport(shuffle, sequence.shuffled() ? "Shuffle on" : "Shuffle off", sequence.shuffled()
                ? com.google.android.exoplayer2.ui.R.drawable.exo_controls_shuffle_on
                : com.google.android.exoplayer2.ui.R.drawable.exo_controls_shuffle_off);
        repeat.setSelected(sequence.repeat() != 0);
        int[] repeatIcons = {com.google.android.exoplayer2.ui.R.drawable.exo_controls_repeat_off,
                com.google.android.exoplayer2.ui.R.drawable.exo_controls_repeat_all,
                com.google.android.exoplayer2.ui.R.drawable.exo_controls_repeat_one};
        labelTransport(repeat, new String[] {"Repeat off", "Repeat all", "Repeat one"}[sequence.repeat()],
                repeatIcons[sequence.repeat()]);
        updateLoopButton();
        configureLoop();
    }

    private void updateUpNextPresentation() {
        boolean headingVisible = !mini && upNextCard.getVisibility() == VISIBLE;
        upNextHeading.setVisibility(headingVisible ? VISIBLE : GONE);
        upNextDivider.setVisibility(headingVisible ? VISIBLE : GONE);
    }

    private static void moveView(View view, ViewGroup parent, ViewGroup.LayoutParams params) {
        moveViewAt(view, parent, params, -1);
    }

    private static void moveViewAt(View view, ViewGroup parent, ViewGroup.LayoutParams params, int index) {
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
        parent.addView(view, index, params);
    }

    private void playUpcoming() {
        if (current == null) return;
        TikTokInbox.Entry upcoming = find(sequence.adjacent(current.id, 1, true));
        if (upcoming != null && !current.id.equals(upcoming.id)) open(upcoming);
    }

    private void beginPlayback() {
        stopEmbed();
        startedPlayback = false;
        loopEndpoint = loops.get(current.id);
        int selected = generation;
        playbackIssue = null;
        ready = false;
        playing = false;
        buffering = false;
        restarting = false;
        duration = elapsed = 0;
        preview = -1;
        progress.setProgress(0);
        enableControl(progress, false);
        elapsedLabel.setText("–:––");
        remainingLabel.setText("−–:––");
        labelPlay("Play");
        status.setText("Select Play in the embedded player");
        pauseYouTube.run();
        if (audible != null && audible != this) audible.suspend();
        audible = this;
        try {
            embed = new TikTokEmbed(getContext(), video, current.id, new TikTokPlaybackAttempt.Events() {
                @Override
                public void sendPlay(TikTokPlaybackAttempt.Play request, boolean rewind) {
                    if (selected == generation && embed != null) embed.sendPlay(request, rewind);
                }

                @Override
                public void completed() {
                    if (selected != generation || embed == null) return;
                    if (loopDialog != null) {
                        status.setText("Preview ended");
                        return;
                    }
                    TikTokInbox.Entry target = find(sequence.adjacent(current.id, 1, true));
                    if (target == null) {
                        stopEmbed();
                        labelPlay("Replay");
                        status.setText("End of inbox");
                    } else if (current.id.equals(target.id)) {
                        Log.i(TikTokEmbed.TAG, "repeat current player mode=" + sequence.repeat());
                        restarting = true;
                        labelPlay("Pause");
                        status.setText("Restarting TikTok…");
                        embed.repeat();
                    } else {
                        open(target);
                    }
                }

                @Override
                public void ready() {
                    if (selected != generation || embed == null) return;
                    ready = true;
                    enableControl(progress, duration > 0);
                    if (playbackIssue != TikTokPlaybackAttempt.Issue.AUTOPLAY) {
                        playbackIssue = null;
                        labelPlay("Play");
                        status.setText("Select Play in the embedded player");
                    }
                }

                @Override
                public void state(int state) {
                    if (selected != generation) return;
                    playing = state == 1;
                    buffering = state == 3;
                    if (playing) {
                        if (!startedPlayback) {
                            boolean restore = (embed != null && embed.leaveProvider()) || provider.hasFocus();
                            provider.setVisibility(GONE);
                            if (restore) play.requestFocus();
                        }
                        startedPlayback = true;
                        if (overlays != null) overlays.confirmedPlayback();
                        restarting = false;
                        playbackIssue = null;
                    }
                    refreshOverlayHold();
                    if (restarting) return;
                    if (playbackIssue == null) {
                        labelPlay(playing ? "Pause" : "Play");
                        status.setText(playing ? "Playing" : state == 3 ? "Buffering…"
                                : state == 2 && startedPlayback ? "Paused" : "Select Play in the embedded player");
                    }
                }

                @Override
                public void time(double time, double total) {
                    if (selected != generation) return;
                    elapsed = time;
                    duration = total;
                    enableControl(progress, ready);
                    updateTime();
                }

                @Override
                public void loopUnconfirmed() {
                    if (selected == generation) status.setText("TikTok did not confirm this rewind");
                }

                @Override
                public void issue(TikTokPlaybackAttempt.Issue issue) {
                    if (selected != generation) return;
                    if (issue.terminal) {
                        unavailable(issue.message);
                        return;
                    }
                    if (playbackIssue == TikTokPlaybackAttempt.Issue.AUTOPLAY
                            && (issue == TikTokPlaybackAttempt.Issue.BRIDGE_TIMEOUT
                            || issue == TikTokPlaybackAttempt.Issue.READY_TIMEOUT)) return;
                    restarting = false;
                    playbackIssue = issue;
                    refreshOverlayHold();
                    labelPlay(playing ? "Pause" : "Play");
                    status.setText(issue.message);
                }
            });
            configureLoop();
            provider.setVisibility(VISIBLE);
        } catch (UnsupportedOperationException unsupported) {
            unavailable("Update Android System WebView to play TikTok · Select Retry");
        } catch (Exception failure) {
            Log.w(TikTokEmbed.TAG, "player setup failed class=" + failure.getClass().getSimpleName());
            unavailable("Could not initialize the TikTok player · Select Retry");
        }
    }

    private void unavailable(String message) {
        stopEmbed();
        labelPlay("Retry");
        enableControl(progress, false);
        status.setText(message);
    }

    private void togglePlayback() {
        if (embed == null) {
            Log.i(TikTokEmbed.TAG, "retry or replay requested");
            beginPlayback();
        } else if (!startedPlayback) {
            enterEmbeddedPlay();
        } else if (playing || buffering || restarting) {
            if (restarting) {
                restarting = false;
                labelPlay("Play");
                status.setText("Pause requested");
            }
            explicitPause = true;
            refreshOverlayHold();
            embed.pause();
        } else {
            playbackIssue = null;
            explicitPause = false;
            refreshOverlayHold();
            status.setText("Starting playback…");
            embed.play();
        }
    }

    private void enterEmbeddedPlay() {
        if (embed == null || startedPlayback) return;
        status.setText("Select Play in the embedded player · Back returns to Edify");
        embed.focusProvider();
    }

    private void toggleLoopEndpoint() {
        loops.setEnabled(current.id, !loops.isEnabled(current.id));
        updateLoopButton();
        configureLoop();
    }

    private void updateLoopButton() {
        boolean enabled = loops.isEnabled(current.id);
        loopEditorButton.setAlpha(enabled ? 1f : .48f);
        loopEditorButton.setContentDescription(enabled ? "Loop Editor" : "Loop Editor · custom endpoint disabled");
    }

    private void configureLoop() {
        if (embed != null) embed.configureLoop(sequence.repeat() == 2 && loopDialog == null,
                loops.effectiveEndpoint(current.id, loopEndpoint));
    }

    private void labelPlay(String label) {
        labelTransport(play, label, "Pause".equals(label)
                ? com.google.android.exoplayer2.ui.R.drawable.exo_icon_pause
                : com.google.android.exoplayer2.ui.R.drawable.exo_icon_play);
    }

    private void labelTransport(Button button, String label, int resource) {
        if (label.contentEquals(button.getContentDescription() == null ? "" : button.getContentDescription())) return;
        button.setText("");
        button.setContentDescription(label);
        Drawable icon = getContext().getDrawable(resource);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(Color.WHITE);
        }
        ((TikTokGlass) button.getBackground()).setIcon(icon);
    }

    private void openLoopEditor() {
        if (embed == null || !embed.hasLoopClock() || duration <= TikTokLoopClock.MINIMUM_SECONDS) {
            android.widget.Toast.makeText(getContext(), "Loop Editor unavailable until TikTok provides a reliable playback clock",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final int selected = generation;
        final double total = duration;
        Dialog dialog = new Dialog(getContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        loopDialog = dialog;
        refreshOverlayHold();
        configureLoop();

        LinearLayout content = column();
        content.setBackgroundResource(R.drawable.edify_catalog_surface);
        content.setPadding(dp(20), dp(14), dp(20), dp(14));
        content.addView(text("Loop Editor", 20));
        content.addView(text("Left / Right adjusts the end · Applies in Repeat One", 13));
        TextView label = text("", 15);
        content.addView(label);
        TextView safetyWarning = text("Near the full duration · TikTok may show related videos", 13);
        content.addView(safetyWarning);
        SeekBar timeline = new SeekBar(getContext());
        timeline.setFocusable(true);
        timeline.setBackgroundResource(R.drawable.edify_glass_tab);
        timeline.setMax(10000);
        timeline.setProgressTintList(ColorStateList.valueOf(Color.rgb(185, 142, 245)));
        timeline.setProgressBackgroundTintList(ColorStateList.valueOf(Color.rgb(85, 74, 97)));
        content.addView(timeline, new LinearLayout.LayoutParams(-1, dp(38)));
        double[] draft = {loopEndpoint > 0 ? TikTokLoopClock.clampEndpoint(loopEndpoint, total) : 0};

        Runnable render = () -> {
            double end = draft[0] == 0 ? total : draft[0];
            String display = String.format(Locale.ROOT, "Start 0.0 s   ·   End %.3f s   ·   Duration %.3f s",
                    end, total);
            label.setText(display + (draft[0] == 0 ? "   ·   Default" : ""));
            safetyWarning.setVisibility(embed != null && embed.endpointNearNaturalEnd(draft[0]) ? VISIBLE : GONE);
            timeline.setContentDescription(display);
            timeline.setProgress((int) Math.round(10000 * end / total));
        };
        timeline.setOnTouchListener((view, event) -> true);
        timeline.setOnKeyListener((view, key, event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                int held = event.getRepeatCount();
                double step = held >= 15 ? 1.0 : held >= 5 ? 0.5 : 0.1;
                double end = draft[0] == 0 ? total : draft[0];
                draft[0] = TikTokLoopClock.clampEndpoint(end + (key == KeyEvent.KEYCODE_DPAD_LEFT ? -step : step), total);
                render.run();
            }
            return true;
        });

        LinearLayout actions = new LinearLayout(getContext());
        content.addView(actions);
        Button usePosition = button("Use current position", () -> {
            if (generation != selected || embed == null || !embed.hasLoopClock()) return;
            double position = embed.confirmedLoopPosition();
            if (position < 0) return;
            draft[0] = TikTokLoopClock.clampEndpoint(position, total);
            render.run();
        });
        Button previewEnd = button("Preview end", () -> {
            if (generation != selected || embed == null || !embed.hasLoopClock()) return;
            double end = draft[0] == 0 ? total : draft[0];
            embed.seek(Math.max(0, end - 2));
            if (!playing) {
                explicitPause = false;
                embed.play();
            }
        });
        Button reset = button("Reset", () -> {
            draft[0] = 0;
            render.run();
        });
        Button save = button(getResources().getString(android.R.string.ok), () -> {
            if (generation == selected && embed != null) {
                loopEndpoint = draft[0];
                loops.set(current.id, loopEndpoint);
            }
            dialog.dismiss();
        });
        for (Button action : new Button[] {usePosition, previewEnd, reset, save}) {
            actions.addView(action, new LinearLayout.LayoutParams(0, dp(43), 1));
        }
        dialog.setOnDismissListener(ignored -> {
            loopDialog = null;
            refreshOverlayHold();
            if (generation == selected) configureLoop();
        });
        dialog.setContentView(content);
        render.run();
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(.15f);
            window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            window.setLayout(Math.min(dp(580), getResources().getDisplayMetrics().widthPixels - dp(48)), -2);
        }
        timeline.requestFocus();
    }

    private boolean move(int direction) {
        TikTokInbox.Entry target = find(sequence.adjacent(current.id, direction, false));
        if (target == null) return false;
        if (current.id.equals(target.id)) beginPlayback();
        else open(target);
        return true;
    }

    private TikTokInbox.Entry find(String id) {
        if (id != null) for (TikTokInbox.Entry entry : entries) if (id.equals(entry.id)) return entry;
        return null;
    }

    private boolean seekKey(int key, KeyEvent event) {
        if (duration <= 0 || embed == null) return false;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                preview = Math.max(0, Math.min(duration, (preview < 0 ? elapsed : preview)
                        + (key == KeyEvent.KEYCODE_DPAD_LEFT ? -5 : 5)));
                updateTime();
            }
            return true;
        }
        if (preview >= 0 && (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER)) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                embed.seek(preview);
                preview = -1;
                refreshOverlayHold();
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_DPAD_DOWN || key == KeyEvent.KEYCODE_DPAD_UP) {
            preview = -1;
            updateTime();
        }
        return false;
    }

    private void updateTime() {
        double displayed = preview < 0 ? elapsed : preview;
        progress.setProgress((int) (1000 * displayed / duration));
        elapsedLabel.setText((preview >= 0 ? "Seek to " : "") + time(displayed));
        remainingLabel.setText("−" + time(duration - displayed));
        refreshOverlayHold();
    }

    private static String time(double seconds) {
        int total = (int) seconds;
        return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    }

    private void stopEmbed() {
        generation++;
        explicitPause = false;
        touchHeld = false;
        consumeTouch = false;
        if (overlays != null) overlays.reset();
        if (loopDialog != null) loopDialog.dismiss();
        if (embed != null) embed.close();
        embed = null;
        if (video != null) video.removeAllViews();
        if (provider != null) provider.setVisibility(GONE);
        if (audible == this) audible = null;
    }

    private void clearPage() {
        if (overlays != null) overlays.reset();
        overlays = null;
        contextOverlay = null;
        if (loopGesture != null) loopGesture.cancel();
        if (upNextArtwork != null) upNextArtwork.bind(null);
        upNextArtwork = null;
        page.removeAllViews();
    }

    private void confirmRemove(TikTokInbox.Entry entry) {
        EdifyConfirmationDialog.show(getContext(), getResources().getText(R.string.edify_tiktok_remove_title),
                entry.title(), R.string.edify_tiktok_remove, () ->
                        inbox.remove(entry.id, () -> android.widget.Toast.makeText(getContext(),
                                "Could not remove TikTok", android.widget.Toast.LENGTH_SHORT).show()));
    }

    public void shareSetup() {
        TikTokReceiver receiver = TikTokReceiver.get(getContext());
        Dialog dialog = new Dialog(getContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout content = column();
        content.setBackgroundResource(R.drawable.edify_catalog_surface);
        content.setPadding(dp(24), dp(12), dp(24), dp(12));
        TextView title = text(getResources().getString(R.string.edify_tiktok_share_setup), 21);
        title.setTypeface(null, Typeface.BOLD);
        content.addView(title);
        TextView endpoint = text("", 15);
        TextView pairing = text("Pairing token hidden", 14);
        boolean[] revealed = {false};
        content.addView(endpoint);
        content.addView(pairing);
        content.addView(button("Reveal or hide token", () -> {
            revealed[0] = !revealed[0];
            pairing.setText(revealed[0] ? receiver.token() : "Pairing token hidden");
        }));
        content.addView(button("Regenerate token", () -> new AlertDialog.Builder(getContext())
                .setTitle("Regenerate pairing token?")
                .setMessage("Update Send to Edify with the new token.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Regenerate", (confirmation, which) -> {
                    receiver.regenerate();
                    pairing.setText(revealed[0] ? receiver.token() : "Pairing token hidden");
                }).show()));
        content.addView(button("Change receiver port", () -> configurePort(receiver)));
        content.addView(text("In Send to Edify, accept URLs from the share sheet. Use Get Contents of URL with POST, "
                + "Authorization: Bearer <pairing token>, and a JSON body with url set to the shared URL. "
                + "Use a trusted home network. HTTP sends the token in plaintext.", 14));
        content.addView(button(getResources().getString(android.R.string.ok), dialog::dismiss));
        ScrollView scroll = new ScrollView(getContext());
        scroll.addView(content);
        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_SECURE);
            window.setGravity(Gravity.CENTER);
            window.setDimAmount(.62f);
        }
        Handler handler = new Handler(Looper.getMainLooper());
        Runnable monitor = new Runnable() {
            @Override public void run() {
                if (!dialog.isShowing()) return;
                String ip = receiver.ip();
                endpoint.setText(receiver.status() + "\nIP " + (ip == null ? "unavailable" : ip)
                        + " · Port " + receiver.port() + "\n" + (ip == null ? "Endpoint unavailable"
                        : "http://" + ip + ":" + receiver.port() + TikTokReceiver.PATH));
                handler.postDelayed(this, 1000);
            }
        };
        dialog.setOnDismissListener(ignored -> handler.removeCallbacks(monitor));
        dialog.show();
        if (window != null) {
            int available = getResources().getDisplayMetrics().widthPixels - dp(48);
            window.setLayout(Math.min(dp(540), Math.max(1, available)), -2);
        }
        monitor.run();
    }

    private void configurePort(TikTokReceiver receiver) {
        EditText field = new EditText(getContext());
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE);
        field.setText(Integer.toString(receiver.port()));
        AlertDialog dialog = new AlertDialog.Builder(getContext()).setTitle("Receiver port")
                .setView(field).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                int port = Integer.parseInt(field.getText().toString());
                if (port < 1024 || port > 65535) throw new NumberFormatException();
                receiver.setPort(port);
                dialog.dismiss();
            } catch (NumberFormatException invalid) {
                field.setError("Use a port from 1024 to 65535");
            }
        });
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(getContext());
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private Button button(String label, Runnable action) {
        Button view = new Button(getContext());
        view.setText(label);
        view.setTextColor(Color.WHITE);
        view.setTextSize(12);
        view.setAllCaps(false);
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setPadding(dp(4), 0, dp(4), 0);
        view.setBackgroundResource(R.drawable.edify_glass_tab);
        view.setOnClickListener(clicked -> action.run());
        return view;
    }

    private Button contextAction(String label, int icon, Runnable action) {
        Button view = button(label, action);
        view.setSingleLine();
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        view.setStateListAnimator(null);
        view.setBackgroundResource(R.drawable.edify_tiktok_action);
        view.setPadding(dp(7), 0, dp(7), 0);
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        view.setCompoundDrawablePadding(dp(4));
        return view;
    }

    private TextView text(String label, int size) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setTextColor(Color.WHITE);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

}
