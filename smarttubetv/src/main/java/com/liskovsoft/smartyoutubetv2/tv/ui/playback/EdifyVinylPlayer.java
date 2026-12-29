package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.smartyoutubetv2.common.prefs.EdifySpeedLock;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.PlayerUIController;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.EdifyPlaylistDialogs;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.EdifyForegroundHeader;

import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import io.reactivex.disposables.Disposable;

final class EdifyVinylPlayer extends FrameLayout {
    private static final Executor ARTWORK = Executors.newSingleThreadExecutor();
    private static final int INK = 0xfff5f3f0;
    private static final int MUTED = 0xffaeb7c9;
    private static final int CHAMPAGNE = 0xffead9bd;
    private static final class NeutralArtwork {
        static final EdifyVinylArtwork INSTANCE = new EdifyVinylArtwork(null);
    }
    private final PlaybackFragment host;
    private final PlaybackPresenter presenter;
    private final VideoLoaderController queue;
    private final EdifyVinylBackdrop backdrop;
    private static final String ARTWORK_BACKGROUND = "artwork_background";
    private final LinearLayout body;
    private final LinearLayout left;
    private final LinearLayout context;
    private final FrameLayout platter;
    private final ImageView record;
    private final Glow glow;
    private final VinylDust dust;
    private final TextView title;
    private final TextView artist;
    private final ImageView heart;
    private final Track progress;
    private final EdifyForegroundHeader header;
    private final TextView elapsed;
    private final TextView remaining;
    private final ImageView shuffle;
    private final ImageView repeat;
    private final ImageView play;
    private final ImageView previous;
    private final ImageView next;
    private final TextView speed;
    private final EdifySpeedGesture speedGesture;
    private final TextView commentsAction;
    private final LinearLayout upcoming;
    private final ImageView upcomingCover;
    private final TextView upcomingTitle;
    private final TextView upcomingArtist;
    private final LinearLayout about;
    private final FrameLayout details;
    private final TextView save;
    private android.animation.ValueAnimator contextAnimation;
    private final ImageView channelPhoto;
    private final TextView channelName;
    private final EdifyVinylComments comments;
    private String upcomingUrl;
    private String channelUrl;
    private String channelId;
    private boolean showingComments;
    private final LyricsStore lyricsStore = new LyricsStore();
    private final LyricsView lyrics;
    private final TextView lyricsAction;
    private final LinearLayout firstActions, secondActions, lastActions;
    private boolean showingLyrics;
    private boolean visibleBehindMenu;
    private final LyricsTransition lyricsTransition;
    private final Runnable sampleLyrics = new Runnable() {
        @Override public void run() {
            if (!showingLyrics || !resumed || !isShown() || getWindowVisibility() != VISIBLE || !host.isPlaying()) return;
            if (host.hasVinylTimeline(videoId)) lyrics.sample(host.getPositionMs());
            postOnAnimationDelayed(this, 24);
        }
    };

    private void restartLyricsSampling() {
        removeCallbacks(sampleLyrics);
        if (showingLyrics && resumed) postOnAnimation(sampleLyrics);
    }
    private interface Activation { boolean run(); }
    private final EdifyVinylRotation rotation = new EdifyVinylRotation();
    private CustomTarget<Bitmap> artworkTarget;
    private Disposable liked;
    private Disposable favoriteWrite;
    private String videoId;
    private String imageUrl;
    private volatile long artworkRevision;
    private long preview = -1;
    private boolean resumed;
    private boolean loaded;
    private boolean favoritePending;
    private View dialogFocus;
    private final Runnable restoreDialogFocus = this::restoreDialogFocus;
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (!resumed || !isAttachedToWindow() || !isShown()) return;
            update();
            postDelayed(this, 250);
        }
    };

    EdifyVinylPlayer(PlaybackFragment host, PlaybackPresenter presenter) {
        super(host.requireContext());
        this.host = host;
        this.presenter = presenter;
        queue = presenter.getController(VideoLoaderController.class);
        backdrop = new EdifyVinylBackdrop(getContext());
        addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout foreground = new LinearLayout(getContext());
        foreground.setOrientation(LinearLayout.VERTICAL);
        addView(foreground, new FrameLayout.LayoutParams(-1, -1));
        setBackgroundColor(0xff10131d);
        setFocusable(false);

        body = new LinearLayout(getContext());
        body.setGravity(Gravity.TOP);
        body.setPadding(dp(30), dp(6), dp(30), dp(16));
        foreground.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        left = new LinearLayout(getContext());
        left.setOrientation(LinearLayout.VERTICAL);
        body.addView(left, new LinearLayout.LayoutParams(0, -1, .46f));
        context = new LinearLayout(getContext());
        context.setOrientation(LinearLayout.VERTICAL);
        context.setPadding(dp(16), dp(14), dp(16), dp(12));
        LinearLayout.LayoutParams contextParams = new LinearLayout.LayoutParams(0, -2, .54f);
        contextParams.leftMargin = dp(22);
        body.addView(context, contextParams);

        platter = new FrameLayout(getContext());
        left.addView(platter, new LinearLayout.LayoutParams(-1, 0, 1));
        glow = new Glow(getContext());
        platter.addView(glow, new FrameLayout.LayoutParams(-1, -1));
        dust = new VinylDust(getContext());
        dust.setDiameter(dp(235));
        platter.addView(dust, new FrameLayout.LayoutParams(-1, -1));
        record = new ImageView(getContext());
        record.setScaleType(ImageView.ScaleType.FIT_CENTER);
        platter.addView(record, new FrameLayout.LayoutParams(dp(235), dp(235), Gravity.CENTER));
        ImageView reflections = new ImageView(getContext());
        reflections.setScaleType(ImageView.ScaleType.FIT_CENTER);
        reflections.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        reflections.setImageBitmap(EdifyVinylArtwork.reflections());
        platter.addView(reflections, new FrameLayout.LayoutParams(dp(235), dp(235), Gravity.CENTER));
        platter.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int diameter = Math.min(dp(280), Math.min(r - l, b - t) - dp(10));
            if (diameter <= 0 || record.getLayoutParams().width == diameter) return;
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) record.getLayoutParams();
            params.width = diameter;
            params.height = diameter;
            dust.setDiameter(diameter);
            record.setLayoutParams(params);
            reflections.setLayoutParams(new FrameLayout.LayoutParams(diameter, diameter, Gravity.CENTER));
        });
        applyArtwork(NeutralArtwork.INSTANCE);

        LinearLayout meta = new LinearLayout(getContext());
        meta.setGravity(Gravity.CENTER_VERTICAL);
        left.addView(meta, new LinearLayout.LayoutParams(-1, dp(58)));
        LinearLayout labels = new LinearLayout(getContext());
        labels.setOrientation(LinearLayout.VERTICAL);
        meta.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        title = new FadingMarqueeTitle(getContext());
        title.setTextSize(23); title.setTextColor(INK); title.setIncludeFontPadding(false);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        title.setMarqueeRepeatLimit(-1);
        title.setFocusable(false);
        title.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        labels.addView(title);
        artist = text(14, MUTED);
        artist.setSingleLine();
        artist.setHorizontallyScrolling(true);
        artist.setHorizontalFadingEdgeEnabled(true);
        artist.setFadingEdgeLength(dp(12));
        artist.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        labels.addView(artist);
        heart = new ImageView(getContext());
        heart.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        focusable(heart, 24);
        heart.setImageResource(R.drawable.edify_favorite_outline);
        heart.setOnClickListener(v -> toggleFavorite());
        meta.addView(heart, new LinearLayout.LayoutParams(dp(44), dp(44)));

        progress = new Track(getContext());
        focusable(progress, 9);
        progress.setContentDescription(getResources().getString(R.string.edify_vinyl_seek));
        progress.setOnClickListener(v -> {
            if (!v.isEnabled() || !host.canSeekVinyl()) return;
            ActivationHalo.start(v);
            if (preview < 0) preview = host.getPositionMs();
            else {
                host.setPositionMs(preview);
                preview = -1;
            }
            update();
        });
        progress.setOnKeyListener((v, key, event) -> {
            if (preview < 0 || key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                long shift = key == KeyEvent.KEYCODE_DPAD_LEFT ? -5000 : 5000;
                preview = Math.max(0, Math.min(host.getDurationMs(), preview + shift));
                update();
            }
            return true;
        });
        progress.setOnFocusChangeListener((v, focused) -> {
            if (!focused) cancelSeek();
        });
        left.addView(progress, new LinearLayout.LayoutParams(-1, dp(20)));
        LinearLayout times = new LinearLayout(getContext());
        elapsed = text(12, MUTED);
        remaining = text(12, MUTED);
        remaining.setGravity(Gravity.END);
        times.addView(elapsed, new LinearLayout.LayoutParams(0, -2, 1));
        times.addView(remaining, new LinearLayout.LayoutParams(0, -2, 1));
        left.addView(times, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout transport = new LinearLayout(getContext());
        transport.setGravity(Gravity.CENTER);
        left.addView(transport, new LinearLayout.LayoutParams(-1, dp(62)));
        shuffle = transport(transport, R.drawable.lb_ic_shuffle, R.string.edify_vinyl_shuffle, 43, () -> {
            if (queue.getSessionShuffleMode() < 0) return false;
            queue.toggleSessionShuffle();
            return true;
        });
        previous = transport(transport, R.drawable.lb_ic_skip_previous, R.string.edify_vinyl_previous, 43, presenter::onPreviousClicked);
        play = transport(transport, R.drawable.lb_ic_play, R.string.edify_vinyl_play, 54, host::toggleVinylPlayback);
        next = transport(transport, R.drawable.lb_ic_skip_next, R.string.edify_vinyl_next, 43, presenter::onNextClicked);
        repeat = transport(transport, R.drawable.lb_ic_loop, R.string.edify_vinyl_repeat, 43, () -> {
            if (queue.getSessionRepeatMode() < 0) return false;
            queue.cycleSessionRepeat();
            return true;
        });
        View[] controls = {shuffle, previous, play, next, repeat};
        for (int i = 0; i < controls.length; i++) {
            View control = controls[i];
            control.setNextFocusUpId(progress.getId());
            control.setNextFocusDownId(control.getId());
            if (i > 0) control.setNextFocusLeftId(controls[i - 1].getId());
            if (i < controls.length - 1) control.setNextFocusRightId(controls[i + 1].getId());
        }
        progress.setNextFocusDownId(play.getId());
        progress.setNextFocusUpId(heart.getId());
        heart.setNextFocusDownId(progress.getId());

        TextView heading = text(19, INK);
        heading.setText(R.string.edify_vinyl_context);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        context.addView(heading);
        upcoming = new LinearLayout(getContext());
        upcoming.setGravity(Gravity.CENTER_VERTICAL);
        upcoming.setPadding(dp(8), dp(5), dp(8), dp(5));
        upcoming.setBackground(contextCard());
        LinearLayout.LayoutParams upcomingParams = new LinearLayout.LayoutParams(-1, dp(59));
        upcomingParams.topMargin = dp(6);
        context.addView(upcoming, upcomingParams);
        upcomingCover = new ImageView(getContext());
        upcomingCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams cover = new LinearLayout.LayoutParams(dp(42), dp(42));
        cover.rightMargin = dp(8);
        upcoming.addView(upcomingCover, cover);
        LinearLayout nextLabels = new LinearLayout(getContext());
        nextLabels.setOrientation(LinearLayout.VERTICAL);
        upcoming.addView(nextLabels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView nextHeading = text(11, 0xffd4dbea);
        nextHeading.setText(R.string.edify_vinyl_up_next);
        nextLabels.addView(nextHeading);
        upcomingTitle = text(14, INK);
        upcomingTitle.setSingleLine(true);
        upcomingTitle.setEllipsize(TextUtils.TruncateAt.END);
        nextLabels.addView(upcomingTitle);
        upcomingArtist = text(11, 0xffd4dbea);
        upcomingArtist.setSingleLine(true);
        upcomingArtist.setEllipsize(TextUtils.TruncateAt.END);
        nextLabels.addView(upcomingArtist);

        details = new FrameLayout(getContext());
        context.addView(details, new LinearLayout.LayoutParams(-1, -2));
        about = new LinearLayout(getContext());
        about.setOrientation(LinearLayout.VERTICAL);
        about.setBackground(new android.graphics.drawable.InsetDrawable(contextCard(), 0, dp(4), 0, 0));
        about.setPadding(dp(8), dp(10), dp(8), dp(6));
        details.addView(about, new FrameLayout.LayoutParams(-1, -2));
        TextView aboutTitle = text(16, INK);
        aboutTitle.setText(R.string.edify_vinyl_about);
        about.addView(aboutTitle);
        LinearLayout channel = new LinearLayout(getContext());
        channel.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams channelParams = new LinearLayout.LayoutParams(-1, -2);
        channelParams.topMargin = dp(6);
        about.addView(channel, channelParams);
        channelPhoto = new ImageView(getContext()) {
            private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF bounds = new RectF();

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                border.setColor(isFocused() ? CHAMPAGNE : 0x55e3ebf5);
                border.setStyle(Paint.Style.STROKE);
                border.setStrokeWidth(dp(1));
                float inset = border.getStrokeWidth() / 2f;
                bounds.set(inset, inset, getWidth() - inset, getHeight() - inset);
                float radius = Build.VERSION.SDK_INT >= 21 ? dp(10) - inset : 0;
                canvas.drawRoundRect(bounds, radius, radius, border);
            }
        };
        channelPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        focusable(channelPhoto, 10);
        if (Build.VERSION.SDK_INT >= 21) channelPhoto.setClipToOutline(true);
        channelPhoto.setOnFocusChangeListener((view, focused) -> view.invalidate());
        channelPhoto.setOnClickListener(v -> {
            Video video = host.getVideo();
            if (!showingComments && channelPhoto.isShown() && video != null && Objects.equals(videoId, video.videoId) && channelId != null) {
                ActivationHalo.start(v);
                presenter.getController(PlayerUIController.class).openVerifiedChannel(channelId);
            }
        });
        channel.addView(channelPhoto, new LinearLayout.LayoutParams(dp(61), dp(61)));
        channelName = text(22, INK);
        channelName.setMaxLines(2);
        channelName.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams channelNameParams = new LinearLayout.LayoutParams(0, -2, 1);
        channelNameParams.leftMargin = dp(12);
        channel.addView(channelName, channelNameParams);

        firstActions = new LinearLayout(getContext());
        firstActions.setGravity(Gravity.CENTER);
        context.addView(firstActions, new LinearLayout.LayoutParams(-1, dp(42)));
        save = action(firstActions, R.string.edify_vinyl_save, R.drawable.edify_vinyl_save, () -> {
            Video video = host.getVideo();
            if (video == null || !video.hasVideo()) return false;
            EdifyPlaylistDialogs.addToPlaylist(getContext(), video, null);
            return true;
        });
        commentsAction = action(firstActions, R.string.edify_vinyl_comments, R.drawable.edify_vinyl_comments, this::toggleComments);
        comments = new EdifyVinylComments(getContext(), commentsAction, save);
        details.addView(comments, new FrameLayout.LayoutParams(-1, -1));

        secondActions = new LinearLayout(getContext());
        secondActions.setGravity(Gravity.CENTER);
        context.addView(secondActions, new LinearLayout.LayoutParams(-1, dp(42)));
        TextView eq = action(secondActions, com.liskovsoft.smartyoutubetv2.common.R.string.edify_eq,
                R.drawable.edify_sound_settings, null);
        eq.setOnClickListener(v -> openDialog(v, com.liskovsoft.smartyoutubetv2.common.R.id.lb_control_high_quality, false));
        speed = action(secondActions, R.string.edify_vinyl_speed, R.drawable.edify_vinyl_speed, null);
        speed.setOnClickListener(v -> {
            if (!EdifySpeedLock.isLocked(getContext()))
                openDialog(v, com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed, true);
        });
        speedGesture = new EdifySpeedGesture(speed, () -> {
            boolean locked = !EdifySpeedLock.isLocked(getContext());
            EdifySpeedLock.setLocked(getContext(), locked);
            if (locked) host.resetSpeedForLock();
            updateSpeedButton();
            ActivationHalo.start(speed);
        });
        lastActions = new LinearLayout(getContext());
        lastActions.setGravity(Gravity.CENTER);
        context.addView(lastActions, new LinearLayout.LayoutParams(-1, dp(42)));
        TextView backgroundToggle = action(lastActions, R.string.edify_animated_background, R.drawable.edify_vinyl_pulse, null);
        context.setBackground(surface(16, 0x89455470, 0x88262b3c, 0x55e3ebf5, true));
        bindBackground(backdrop, backgroundToggle, eq, speed);
        lyrics = new LyricsView(getContext());
        lyrics.setVisibility(GONE);
        lyrics.setBackground(contextCard());
        details.addView(lyrics, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout lyricsRow = new LinearLayout(getContext());
        lyricsRow.setGravity(Gravity.CENTER);
        context.addView(lyricsRow, new LinearLayout.LayoutParams(-1, dp(42)));
        lyricsAction = action(lyricsRow, R.string.edify_show_lyrics, R.drawable.edify_vinyl_lyrics, this::toggleLyrics);
        lyricsTransition = new LyricsTransition(context, details, about, lyrics, upcoming,
                firstActions, secondActions, lastActions);
        backgroundToggle.setNextFocusDownId(lyricsAction.getId());
        lyricsAction.setNextFocusUpId(backgroundToggle.getId());
        lyricsAction.setNextFocusLeftId(play.getId());
        backgroundToggle.setNextFocusLeftId(play.getId());
        eq.setNextFocusLeftId(play.getId());
        eq.setNextFocusUpId(save.getId());
        eq.setNextFocusRightId(speed.getId());
        speed.setNextFocusLeftId(eq.getId());
        speed.setNextFocusUpId(commentsAction.getId());
        save.setNextFocusDownId(eq.getId());
        commentsAction.setNextFocusDownId(speed.getId());
        save.setNextFocusRightId(commentsAction.getId());
        commentsAction.setNextFocusLeftId(save.getId());
        heart.setNextFocusRightId(save.getId());
        repeat.setNextFocusRightId(save.getId());
        save.setNextFocusLeftId(play.getId());
        channelPhoto.setNextFocusLeftId(heart.getId());
        channelPhoto.setNextFocusDownId(save.getId());
        details.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            boolean ready = showingComments && contextAnimation == null && b > t;
            comments.setReadingReady(ready);
        });
        body.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (showingComments && (b - t != ob - ot || r - l != or - ol)) resizeContext(false);
        });
        View.OnKeyListener contextUp = (v, key, event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_UP || !showingComments) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && contextAnimation == null) comments.enterManual();
            return true;
        };
        save.setOnKeyListener(contextUp);
        commentsAction.setOnKeyListener(contextUp);

        entryFocus = new PlaybackEntryFocus(play);
        header = new EdifyForegroundHeader(host.requireActivity(), play);
        foreground.addView(header, 0, new LinearLayout.LayoutParams(-1, -2));
        heart.setNextFocusUpId(header.entryId());
    }

    boolean consumeBack() {
        return comments.exitManual() || cancelSeek();
    }

    private ImageView transport(LinearLayout row, int icon, int label, int size, Activation action) {
        ImageView button = new ImageView(getContext());
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(9), dp(9), dp(9), dp(9));
        button.setImageResource(icon);
        button.setColorFilter(INK);
        button.setContentDescription(getResources().getString(label));
        focusable(button, size / 2);
        button.setOnClickListener(v -> {
            if (v.isEnabled() && action.run()) ActivationHalo.start(v);
            update();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(size), dp(size));
        params.setMargins(dp(4), 0, dp(4), 0);
        row.addView(button, params);
        return button;
    }

    private TextView action(LinearLayout row, int label, int icon, Activation click) {
        boolean full = icon == R.drawable.edify_vinyl_pulse || icon == R.drawable.edify_vinyl_lyrics;
        TextView button = icon == R.drawable.edify_vinyl_pulse ? new AnimatedBackgroundButton(getContext())
                : full ? new CenteredAction(getContext()) : text(13, INK);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        button.setCompoundDrawablePadding(dp(full ? 7 : 4));
        button.setText(label);
        if (button instanceof AnimatedBackgroundButton) {
            button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            button.setPaddingRelative(dp(12), 0, dp(54), 0);
            button.setSingleLine(true);
        }
        focusable(button, 18);
        if (click != null) button.setOnClickListener(v -> {
            if (v.isEnabled() && click.run()) ActivationHalo.start(v);
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(38), 1);
        params.setMargins(dp(3), 0, dp(3), 0);
        row.addView(button, params);
        return button;
    }

    /** Center the icon and label as one unit without narrowing the full-width focus target. */
    static final class CenteredAction extends TextView {
        CenteredAction(Context context) {
            super(context);
            setTextSize(13);
            setTextColor(INK);
            setIncludeFontPadding(false);
        }

        @Override protected void onTextChanged(CharSequence text, int start, int before, int count) {
            super.onTextChanged(text, start, before, count);
            requestLayout();
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            Drawable icon = getCompoundDrawablesRelative()[0];
            if (icon == null || getLayout() == null) return;
            int offset = Math.max(0, Math.round((getLayout().getWidth() - getLayout().getLineWidth(0)) / 2));
            if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) offset = -offset;
            icon.setBounds(offset, 0, offset + icon.getIntrinsicWidth(), icon.getIntrinsicHeight());
        }
    }

    private void focusable(View control, int radius) {
        control.setId(View.generateViewId());
        control.setFocusable(true);
        control.setBackground(focusSurface(radius, control instanceof TextView || control == channelPhoto));
    }

    private Drawable focusSurface(int radius, boolean contextAction) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_selected, android.R.attr.state_focused},
                surface(radius, 0x805b9bdc, 0x48447fb9, CHAMPAGNE, contextAction));
        states.addState(new int[]{android.R.attr.state_focused},
                surface(radius, 0x60f2f6ff, 0x32c3cedf, CHAMPAGNE, contextAction));
        states.addState(new int[]{android.R.attr.state_selected},
                surface(radius, 0x46e3efff, 0x289ab8df, 0x99c9d9ee, contextAction));
        states.addState(new int[]{}, surface(radius, 0x30edf3fc, 0x14c4cddd, 0x55e3ebf5, contextAction));
        return states;
    }

    static int lighterGlass(int color) {
        return (color & 0x00ffffff) | (Math.round((color >>> 24) * .29f) << 24);
    }

    private GradientDrawable surface(int radius, int top, int bottom, int border, boolean contextAction) {
        if (contextAction) {
            top = lighterGlass(top);
            bottom = lighterGlass(bottom);
        }
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        background.setCornerRadius(dp(radius));
        background.setStroke(dp(1), border);
        return background;
    }

    private GradientDrawable contextCard() {
        return surface(10, 0x32e2ebff, 0x1dbecce6, 0x42e3ebf5, true);
    }

    private TextView text(int sp, int color) {
        TextView view = new TextView(getContext());
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    private void openDialog(View source, int action, boolean longAction) {
        if (!source.isEnabled() || host.getVideo() == null) return;
        ActivationHalo.start(source);
        dialogFocus = findFocus();
        AppDialogPresenter.instance(getContext()).setOnFinish(restoreDialogFocus);
        if (longAction) presenter.onButtonLongClicked(action, 0);
        else presenter.onButtonClicked(action, 0);
    }

    private long focusVisit;

    private void restoreDialogFocus() {
        View control = dialogFocus;
        dialogFocus = null;
        long visit = focusVisit;
        if (control != null && control.isShown()) control.post(() -> {
            if (visit == focusVisit && control.isAttachedToWindow() && control.isShown()) control.requestFocus();
        });
    }

    private final PlaybackEntryFocus entryFocus;

    void resume() {
        visibleBehindMenu = false;
        resumed = true;
        restartLyricsSampling();
        updateBackdrop();
        title.setSelected(Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
        if (showingLyrics) syncLyrics(true);
        else if (showingComments) resizeContext(false);
        else finishContextResize(details.getHeight());
        comments.setForeground(true);
        removeCallbacks(refresh);
        refresh.run();
        if (EdifyForegroundHeader.consumePlaybackEntry()) {
            focusVisit++;
            dialogFocus = null;
            entryFocus.arm();
        } else if (!hasFocus()) play.requestFocus();
        if (!isShown()) post(() -> {
            if (resumed) {
                removeCallbacks(refresh);
                refresh.run();
            }
        });
    }

    void pause() {
        entryFocus.cancel();
        visibleBehindMenu = dialogFocus != null || AppDialogPresenter.instance(getContext()).isDialogShown();
        lyricsTransition.finish();
        removeCallbacks(sampleLyrics);
        speedGesture.cancel();
        title.setSelected(false);
        cancelContextResize();
        resumed = false;
        updateBackdrop();
        comments.setForeground(false);
        removeCallbacks(refresh);
        updateRotation(visibleBehindMenu && host.isPlaying());
        header.update(host.getVideo(), false);
        cancelSeek();
    }

    void stopMotion() {
        visibleBehindMenu = false;
        rotation.update(record, false);
        dust.setMotion(false, false);
        backdrop.updateMotion(false);
    }

    void clear() {
        pause();
        stopMotion();
        bind(null);
        AppDialogPresenter.instance(getContext()).removeOnFinish(restoreDialogFocus);
        dialogFocus = null;
        comments.reset();
        header.update(null, false);
        updateContext(null);
    }

    boolean cancelSeek() {
        if (preview < 0) return false;
        preview = -1;
        if (resumed) update();
        return true;
    }

    void onVideoSet(Video video) {
        if (!resumed) return;
        bind(video);
        updateContext(video);
    }

    void updatePlaybackAnimation() {
        restartLyricsSampling();
        if (!resumed && !visibleBehindMenu) return;
        Video video = host.getVideo();
        boolean moving = video != null && host.isPlaying();
        updateRotation(moving);
        if (resumed) header.update(video, moving);
    }

    private void update() {
        Video video = host.getVideo();
        bind(video);
        boolean playing = video != null && host.isPlaying();
        updateRotation(playing);
        header.update(video, playing && resumed);
        setIcon(play, playing ? R.drawable.lb_ic_pause : R.drawable.lb_ic_play);
        play.setContentDescription(getResources().getString(playing ? R.string.edify_vinyl_pause : R.string.edify_vinyl_play));
        int shuffleState = queue.getSessionShuffleMode();
        int repeatState = queue.getSessionRepeatMode();
        enabled(shuffle, shuffleState >= 0);
        enabled(repeat, repeatState >= 0);
        shuffle.setColorFilter(shuffleState == 1 ? CHAMPAGNE : INK);
        repeat.setColorFilter(repeatState > 0 ? CHAMPAGNE : INK);
        setIcon(repeat, repeatState == 2 ? R.drawable.lb_ic_loop_one : R.drawable.lb_ic_loop);
        enabled(previous, queue.canNavigatePrevious());
        enabled(next, queue.canNavigateNext());
        updateContext(video);
        syncLyrics(false);

        long duration = video != null && !video.isLive && !video.isUpcoming ? host.getDurationMs() : 0;
        if (duration == Long.MAX_VALUE) duration = 0;
        enabled(progress, duration > 0 && host.canSeekVinyl());
        if (!progress.isEnabled()) preview = -1;
        long position = Math.max(0, preview >= 0 ? preview : video != null ? host.getPositionMs() : 0);
        progress.setValues(duration, position, host.vinylBufferedPosition(), preview >= 0);
        setText(elapsed, video != null ? timestamp(position) : "—");
        setText(remaining, duration > 0 ? "−" + timestamp(Math.max(0, duration - position)) : "—");
        updateSpeedButton();
    }

    private void updateSpeedButton() {
        boolean locked = EdifySpeedLock.isLocked(getContext());
        speed.setTextColor(locked ? 0xff8790a0 : INK);
        android.graphics.drawable.Drawable icon = speed.getCompoundDrawablesRelative()[0];
        if (icon != null) icon.setAlpha(locked ? 130 : 255);
        float rate = host.getSpeed();
        speed.setContentDescription(locked ? getResources().getString(R.string.edify_vinyl_speed_locked)
                : rate > 0 ? getResources().getString(R.string.edify_vinyl_speed_value, rate) : speed.getText());
    }

    static void bindBackground(EdifyVinylBackdrop backdrop, TextView button, View sound, View speed) {
        android.content.SharedPreferences preferences = backdrop.getContext().getSharedPreferences("edify_vinyl", 0);
        Runnable render = () -> {
            boolean enabled = preferences.getBoolean(ARTWORK_BACKGROUND, true);
            backdrop.showArtwork(enabled);
            button.setText(R.string.edify_animated_background);
            if (button instanceof AnimatedBackgroundButton) ((AnimatedBackgroundButton) button).setChecked(enabled);
        };
        render.run();
        button.setOnClickListener(v -> {
            preferences.edit().putBoolean(ARTWORK_BACKGROUND, !preferences.getBoolean(ARTWORK_BACKGROUND, true)).apply();
            render.run();
            ActivationHalo.start(v);
        });
        sound.setNextFocusDownId(button.getId());
        speed.setNextFocusDownId(button.getId());
        button.setNextFocusUpId(sound.getId());
    }

    private boolean toggleLyrics() {
        boolean fromComments = showingComments;
        if (fromComments) setComments(false);
        cancelContextResize();
        showingLyrics = !showingLyrics;
        lyricsAction.requestFocus();
        lyricsAction.setSelected(showingLyrics);
        lyricsAction.setText(showingLyrics ? R.string.edify_hide_lyrics : R.string.edify_show_lyrics);
        lyricsTransition.change(showingLyrics, body.getHeight() - body.getPaddingTop() - body.getPaddingBottom(),
                host.getVideo() != null && queue.peekContextNext() != null, fromComments ? comments : null);
        restartLyricsSampling();
        heart.setNextFocusRightId(showingLyrics ? lyricsAction.getId() : save.getId());
        repeat.setNextFocusRightId(heart.getNextFocusRightId());
        lyricsAction.setNextFocusUpId(showingLyrics ? heart.getId() : lastActions.getChildAt(0).getId());
        updateContext(host.getVideo());
        if (showingLyrics) syncLyrics(true);
        else lyricsStore.reset();
        return true;
    }

    void syncLyrics(boolean seek) {
        if (!showingLyrics || !resumed) return;
        Video video = host.getVideo();
        if (video == null || !Objects.equals(videoId, video.videoId) || video.isLive || video.isUpcoming) {
            lyrics.display(Lyrics.MISSING, 0, true);
            return;
        }
        if (!host.hasVinylTimeline(videoId)) {
            lyrics.display(Lyrics.LOADING, 0, true);
            return;
        }
        Lyrics value = lyricsStore.current(videoId, musicTitle(video.title, video.getTitleFull()),
                video.getAuthor(), host.getDurationMs());
        lyrics.display(value, host.getPositionMs(), seek);
    }

    private boolean toggleComments() {
        if (showingLyrics) return false;
        lyricsTransition.finish();
        commentsAction.requestFocus();
        setDetailsHeight(details.getHeight());
        setComments(!showingComments);
        updateChannelFocus();
        resizeContext(true);
        return true;
    }

    private void setComments(boolean visible) {
        showingComments = visible;
        commentsAction.setSelected(showingComments);
        comments.setReadingReady(false);
        about.setDescendantFocusability(showingComments ? FOCUS_BLOCK_DESCENDANTS : FOCUS_AFTER_DESCENDANTS);
        about.setVisibility(showingComments ? GONE : VISIBLE);
        comments.show(showingComments);
    }

    private void updateChannelFocus() {
        boolean available = !lyricsTransition.running() && !showingLyrics && !showingComments && channelId != null;
        enabled(channelPhoto, available);
        channelPhoto.setClickable(available);
        int up = available ? channelPhoto.getId() : View.NO_ID;
        save.setNextFocusUpId(up);
        commentsAction.setNextFocusUpId(up);
    }

    private void resizeContext(boolean animate) {
        if (body.getHeight() == 0 || details.getWidth() == 0) return;
        int start = details.getHeight();
        cancelContextResize();
        int target;
        if (showingComments) {
            int fixed = context.getPaddingTop() + context.getPaddingBottom();
            for (int i = 0; i < context.getChildCount(); i++) {
                View child = context.getChildAt(i);
                if (child == details || child.getVisibility() == GONE) continue;
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) child.getLayoutParams();
                fixed += child.getMeasuredHeight() + params.topMargin + params.bottomMargin;
            }
            target = Math.max(0, body.getHeight() - body.getPaddingTop() - body.getPaddingBottom() - fixed);
        } else {
            about.measure(MeasureSpec.makeMeasureSpec(details.getWidth(), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            target = about.getMeasuredHeight();
        }
        comments.setReadingReady(false);
        if (!animate || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) || start == target) {
            finishContextResize(target);
            return;
        }
        contextAnimation = ValueAnimator.ofInt(start, target);
        contextAnimation.setDuration(350);
        contextAnimation.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        contextAnimation.addUpdateListener(value -> setDetailsHeight((Integer) value.getAnimatedValue()));
        contextAnimation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (animation == contextAnimation) finishContextResize(target);
            }
        });
        contextAnimation.start();
    }

    private void cancelContextResize() {
        if (contextAnimation == null) return;
        ValueAnimator previous = contextAnimation;
        contextAnimation = null;
        previous.cancel();
    }

    private void setDetailsHeight(int height) {
        if (details.getLayoutParams().height == height) return;
        details.getLayoutParams().height = height;
        details.requestLayout();
    }

    private void finishContextResize(int height) {
        contextAnimation = null;
        setDetailsHeight(showingComments ? height : LinearLayout.LayoutParams.WRAP_CONTENT);
        if (showingComments && height > 0 && details.getHeight() == height) comments.setReadingReady(true);
    }

    private void updateContext(Video video) {
        Video upcomingVideo = video == null ? null : queue.peekContextNext();
        int visibility = showingLyrics || upcomingVideo == null ? GONE : VISIBLE;
        if (!lyricsTransition.running() && upcoming.getVisibility() != visibility) {
            upcoming.setVisibility(visibility);
            if (showingComments && isAttachedToWindow()) {
                androidx.core.view.OneShotPreDrawListener.add(context, () -> {
                    if (resumed && showingComments) resizeContext(true);
                });
            }
        }
        setText(upcomingTitle, upcomingVideo == null ? null : upcomingVideo.getTitleFull());
        setText(upcomingArtist, upcomingVideo == null ? null : upcomingVideo.getAuthor());
        String nextUrl = upcomingVideo == null ? null : upcomingVideo.getCardImageUrl();
        if (!Objects.equals(upcomingUrl, nextUrl)) {
            upcomingUrl = nextUrl;
            setThumbnail(upcomingCover, nextUrl, 88);
        }

        String id = video == null ? null : video.channelId;
        channelId = id != null && id.matches("UC[A-Za-z0-9_-]{22}") ? id : null;
        updateChannelFocus();
        setText(channelName, video == null ? null : video.author);
        String photo = presenter.getContextChannelPhoto(videoId);
        if (!Objects.equals(channelUrl, photo)) {
            channelUrl = photo;
            setThumbnail(channelPhoto, photo, 128);
        }
        channelPhoto.setContentDescription(channelName.getText());
        comments.bind(videoId, presenter.getContextCommentsKey(videoId));
    }

    private void setThumbnail(ImageView image, String url, int size) {
        Glide.with(getContext().getApplicationContext()).load(url).override(size, size).centerCrop()
                .placeholder(R.drawable.card_placeholder).error(R.drawable.card_placeholder).into(image);
    }

    private void bind(Video video) {
        String id = video == null ? null : video.videoId;
        boolean changed = !Objects.equals(id, videoId) || !loaded;
        if (changed) {
            lyricsStore.reset();
            lyrics.display(Lyrics.LOADING, 0, true);
            loaded = true;
            preview = -1;
            if (liked != null) liked.dispose();
            if (favoriteWrite != null) favoriteWrite.dispose();
            favoritePending = false;
            videoId = id;
            title.setText(null);
            artist.setText(null);
            renderLiked(false);
            enabled(heart, id != null);
            if (id != null) {
                liked = LocalFavorites.get(getContext()).observeLiked(id).subscribe(value -> {
                    if (id.equals(videoId)) renderLiked(value);
                }, ignored -> {});
            }
        }
        if (video != null) {
            String currentTitle = musicTitle(video.title, video.getTitleFull());
            if (!TextUtils.isEmpty(currentTitle)) setText(title, currentTitle);
            String author = video.author;
            if (!TextUtils.isEmpty(author)) setText(artist, author);
        }
        String url = video == null ? null : video.getCardImageUrl();
        if (!changed && (TextUtils.isEmpty(url) || Objects.equals(url, imageUrl))) return;
        imageUrl = url;
        loadArtwork(url);
    }

    private void toggleFavorite() {
        Video video = host.getVideo();
        if (!heart.isEnabled() || videoId == null || favoritePending || video == null || !Objects.equals(videoId, video.videoId)) return;
        String id = video.videoId;
        favoritePending = true;
        ActivationHalo.start(heart);
        favoriteWrite = LocalFavorites.get(getContext()).toggle(video).subscribe(value -> {
            if (id.equals(videoId)) {
                favoritePending = false;
                renderLiked(value);
            }
        }, error -> {
            if (id.equals(videoId)) favoritePending = false;
        });
    }

    private void renderLiked(boolean value) {
        heart.setImageResource(value ? R.drawable.edify_favorite_filled : R.drawable.edify_favorite_outline);
        heart.setContentDescription(getResources().getString(value
                ? R.string.edify_vinyl_unfavorite : R.string.edify_vinyl_favorite));
    }

    private void loadArtwork(String url) {
        long revision = ++artworkRevision;
        if (artworkTarget != null) Glide.with(getContext().getApplicationContext()).clear(artworkTarget);
        artworkTarget = null;
        EdifyVinylArtwork cached = url == null ? null : EdifyVinylArtwork.CACHE.get(url);
        applyArtwork(cached != null ? cached : NeutralArtwork.INSTANCE);
        if (TextUtils.isEmpty(url) || cached != null) return;
        artworkTarget = new CustomTarget<Bitmap>(EdifyVinylArtwork.LABEL_SIZE, EdifyVinylArtwork.LABEL_SIZE) {
            @Override public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                if (revision != artworkRevision) return;
                Bitmap copy = resource.copy(Bitmap.Config.ARGB_8888, false);
                if (copy == null) return;
                ARTWORK.execute(() -> {
                    if (revision != artworkRevision) {
                        copy.recycle();
                        return;
                    }
                    EdifyVinylArtwork artwork = new EdifyVinylArtwork(copy);
                    copy.recycle();
                    EdifyVinylArtwork.CACHE.put(url, artwork);
                    post(() -> {
                        if (revision == artworkRevision && isAttachedToWindow()) applyArtwork(artwork);
                    });
                });
            }

            @Override public void onLoadCleared(@Nullable Drawable placeholder) {}
        };
        Glide.with(getContext().getApplicationContext()).asBitmap().load(url)
                .centerCrop().disallowHardwareConfig().into(artworkTarget);
    }

    private void applyArtwork(EdifyVinylArtwork artwork) {
        backdrop.setImageBitmap(artwork.backdrop);
        updateBackdrop();
        record.setImageBitmap(artwork.record);
        glow.setPalette(artwork.primary, artwork.secondary);
        dust.setPalette(artwork.dust);
    }

    private void updateRotation(boolean moving) {
        boolean visible = motionVisible() && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
        rotation.update(record, visible && moving);
        dust.setMotion(visible, moving);
    }

    private boolean motionVisible() {
        return EdifyVinylRotation.visible(resumed, visibleBehindMenu, isAttachedToWindow() && isShown(),
                getWindowVisibility() == VISIBLE);
    }

    private void updateBackdrop() {
        backdrop.updateMotion(motionVisible()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()));
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (record != null && host != null) {
            updateBackdrop();
            updateRotation(motionVisible() && host.isPlaying());
            restartLyricsSampling();
        }
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (record != null && host != null) {
            updateBackdrop();
            updateRotation(motionVisible() && host.isPlaying());
            restartLyricsSampling();
        }
        if (title != null) title.setSelected(visibility == VISIBLE && resumed
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()));
    }

    @Override protected void onDetachedFromWindow() {
        clear();
        super.onDetachedFromWindow();
    }

    private void enabled(View view, boolean available) {
        if (view.isEnabled() == available) return;
        view.setEnabled(available);
        if (view != progress) view.setAlpha(available ? 1 : .45f);
        if (!available && view.hasFocus()) play.requestFocus();
        view.setFocusable(available);
    }

    private static void setIcon(ImageView view, int icon) {
        if (!Integer.valueOf(icon).equals(view.getTag())) {
            view.setTag(icon);
            view.setImageResource(icon);
        }
    }

    private static void setText(TextView view, CharSequence text) {
        if (!TextUtils.equals(view.getText(), text)) view.setText(text);
    }

    static String musicTitle(String original, String current) {
        if (current != null && "OK".equals(current.trim()) && !"OK".equals(original)) return original;
        return current;
    }

    static String timestamp(long ms) {
        long seconds = Math.max(ms, 0) / 1000;
        long hours = seconds / 3600;
        return hours == 0 ? String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d:%02d", hours, seconds / 60 % 60, seconds % 60);
    }

    static float trackFraction(long value, long duration) {
        return duration > 0 ? Math.min(1f, Math.max(0L, value) / (float) duration) : 0f;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private final class Track extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float ratio;
        private float buffered;
        private boolean seeking;

        Track(Context context) {
            super(context);
            paint.setStrokeWidth(dp(2));
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        void setValues(long duration, long position, long buffer, boolean previewing) {
            ratio = trackFraction(position, duration);
            buffered = trackFraction(buffer, duration);
            seeking = previewing;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float start = dp(6);
            float end = Math.max(start, getWidth() - start);
            float center = getHeight() / 2f;
            float played = start + (end - start) * ratio;
            paint.setColor(0xff515968);
            canvas.drawLine(start, center, end, center, paint);
            paint.setColor(0xff777f8e);
            if (buffered > 0) canvas.drawLine(start, center, start + (end - start) * buffered, center, paint);
            paint.setColor(!isEnabled() ? MUTED : seeking ? CHAMPAGNE : INK);
            if (ratio > 0) canvas.drawLine(start, center, played, center, paint);
            if (isEnabled()) canvas.drawCircle(played, center, dp(3), paint);
        }
    }

    private static final class Glow extends View {
        private final Paint paint = new Paint();
        private final RectF bounds = new RectF();
        private Shader first;
        private Shader second;
        private int primary;
        private int secondary;

        Glow(Context context) {
            super(context);
        }

        void setPalette(int first, int second) {
            primary = first;
            secondary = second;
            rebuild();
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            rebuild();
        }

        private void rebuild() {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            bounds.set(0, 0, w, h);
            first = radial(w, h, .43f, .49f, primary);
            second = radial(w, h, .59f, .53f, secondary);
            invalidate();
        }

        private static Shader radial(float width, float height, float x, float y, int color) {
            float centerX = width * x;
            float centerY = height * y;
            float radius = Math.min(Math.min(centerX, width - centerX), Math.min(centerY, height - centerY)) * .98f;
            return new RadialGradient(centerX, centerY, radius, color, color & 0x00ffffff, Shader.TileMode.CLAMP);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (first == null) return;
            paint.setShader(first);
            canvas.drawRect(bounds, paint);
            paint.setShader(second);
            canvas.drawRect(bounds, paint);
        }
    }
}
