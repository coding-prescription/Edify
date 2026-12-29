package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyFocusGlow;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyFocusTransition;


/** One recycled gallery tile. Its focus shadow fits inside the tile's own gutters. */
final class EdifyPlaylistGalleryCard extends FrameLayout {
    private static final int RADIUS_DP = 12;
    private static final int METADATA_DP = 78;
    private static final int GAP_DP = 18;
    private final float density = getResources().getDisplayMetrics().density;
    private final int inset = dp(EdifyFocusGlow.SPREAD_DP);
    private final RectF bounds = new RectF();
    private final Path clip = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final DashPathEffect dashes = new DashPathEffect(new float[]{dp(5), dp(4)}, 0);
    private final EdifyFocusGlow glow = new EdifyFocusGlow(getContext(), RADIUS_DP);
    private final EdifyFocusTransition transition = new EdifyFocusTransition(this);
    private final ImageView cover;
    private final LinearLayout metadata;
    private final TextView title;
    private final TextView count;
    private final View play;
    private final Paint playPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path triangle = new Path();
    private final RectF progressBounds = new RectF();
    private final Runnable completeHold = this::finishHold;
    private long holdStart = -1;
    private int heldKey;
    private boolean triggered;
    private Runnable openAction;
    private Runnable playAction;
    private Runnable optionsAction;
    private final LinearLayout creation;
    private final LinearLayout management;
    private final Button remove;
    private final Button rename;
    interface Viewport { int width(); }

    private final Viewport viewport;
    private boolean placeholder;

    EdifyPlaylistGalleryCard(Context context, Viewport viewport) {
        super(context);
        this.viewport = viewport;
        setFocusable(true);
        setDescendantFocusability(FOCUS_BEFORE_DESCENDANTS);
        setWillNotDraw(false);
        setPadding(dp(GAP_DP / 2), inset, dp(GAP_DP / 2), inset);
        cover = new ImageView(context);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(cover, new LayoutParams(-1, 0, Gravity.TOP));

        metadata = new LinearLayout(context);
        metadata.setOrientation(LinearLayout.VERTICAL);
        metadata.setPadding(dp(12), dp(10), dp(12), dp(8));
        title = label(17, Color.WHITE);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        count = label(13, 0xffbac4d2);
        metadata.addView(title);
        metadata.addView(count);
        addView(metadata, new LayoutParams(-1, dp(METADATA_DP), Gravity.BOTTOM));

        play = new View(context) {
            @Override protected void onDraw(Canvas canvas) {
                drawPlay(canvas, getWidth() / 2f, getHeight() / 2f);
            }
        };
        play.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams playParams = new LayoutParams(dp(32), dp(32), Gravity.TOP | Gravity.END);
        playParams.setMarginEnd(dp(8));
        addView(play, playParams);

        creation = new LinearLayout(context);
        creation.setGravity(Gravity.CENTER);
        creation.setOrientation(LinearLayout.VERTICAL);
        TextView plus = label(26, 0xfff7e6c8);
        plus.setText("+");
        plus.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x22f7e6c8);
        circle.setStroke(dp(1), 0x55f7e6c8);
        plus.setBackground(circle);
        creation.addView(plus, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView createLabel = label(16, Color.WHITE);
        createLabel.setText(R.string.edify_gallery_create_card);
        LinearLayout.LayoutParams createParams = new LinearLayout.LayoutParams(-2, -2);
        createParams.topMargin = dp(10);
        creation.addView(createLabel, createParams);
        addView(creation, new LayoutParams(-1, -1));

        management = new LinearLayout(context);
        management.setOrientation(LinearLayout.VERTICAL);
        management.setGravity(Gravity.CENTER);
        management.setBackgroundColor(0x950d1118);
        remove = managementButton(R.string.edify_gallery_remove, R.drawable.edify_gallery_remove);
        rename = managementButton(R.string.edify_gallery_rename, R.drawable.edify_likes_action);
        ((LinearLayout.LayoutParams) rename.getLayoutParams()).topMargin = dp(8);
        addView(management, new LayoutParams(-1, -1));
        setManagement(null, null);
    }

    private Button managementButton(int label, int background) {
        Button button = new Button(getContext());
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setBackgroundResource(background);
        button.setFocusable(true);
        button.setPadding(0, 0, 0, 0);
        button.setOnFocusChangeListener((v, focused) -> updateFocus());
        management.addView(button, new LinearLayout.LayoutParams(dp(108), dp(34)));
        return button;
    }

    void setManagement(Runnable removeAction, Runnable renameAction) {
        boolean editing = removeAction != null;
        cancelHold();
        management.setVisibility(editing ? VISIBLE : GONE);
        setFocusable(!editing);
        if (editing) play.setVisibility(GONE);
        remove.setOnClickListener(editing ? v -> removeAction.run() : null);
        rename.setOnClickListener(editing ? v -> renameAction.run() : null);
    }

    int managementFocus() {
        return rename.hasFocus() ? 2 : remove.hasFocus() ? 1 : 0;
    }

    boolean focusGalleryTarget(int control) {
        if (management.getVisibility() != VISIBLE) return requestFocus();
        return (control == 2 ? rename : remove).requestFocus();

    }

    void bind(Video video, Integer trackCount, Runnable openAction, Runnable playAction, Runnable optionsAction) {
        cancelHold();
        setManagement(null, null);
        this.openAction = openAction;
        this.playAction = playAction;
        this.optionsAction = optionsAction;
        placeholder = false;
        cover.setVisibility(VISIBLE);
        metadata.setVisibility(VISIBLE);
        play.setVisibility(playAction == null ? GONE : VISIBLE);
        creation.setVisibility(GONE);
        title.setText(video.getTitle());
        count.setText(trackCount == null ? null
                : getResources().getQuantityString(R.plurals.edify_gallery_track_count, trackCount, trackCount));
        count.setVisibility(trackCount == null ? GONE : VISIBLE);
        setContentDescription(null);
        if (playAction != null) setContentDescription(getResources().getString(
                R.string.edify_gallery_hold_description, video.getTitle()));
        Glide.with(cover).load(video.getCardImageUrl()).centerCrop()
                .placeholder(R.drawable.edify_playlist_cover_fallback)
                .error(R.drawable.edify_playlist_cover_fallback).into(cover);
        transition.setFocused(hasFocus());
        invalidate();
    }

    void bindCreation() {
        cancelHold();
        openAction = playAction = optionsAction = null;
        setManagement(null, null);
        placeholder = true;
        cover.setVisibility(GONE);
        metadata.setVisibility(GONE);
        play.setVisibility(GONE);
        creation.setVisibility(VISIBLE);
        setContentDescription(getResources().getString(R.string.edify_gallery_create_card));
        transition.setFocused(hasFocus());
        invalidate();
    }

    void clear() {
        Glide.with(getContext().getApplicationContext()).clear(cover);
        setOnLongClickListener(null);
        setLongClickable(false);
        setManagement(null, null);
        cancelHold();
        openAction = playAction = optionsAction = null;
        transition.reset(false);
    }

    static int edgePadding(Context context) {
        return Math.round(19 * context.getResources().getDisplayMetrics().density);
    }

    static int artworkSize(int viewport, int gap, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, Math.round(viewport / 4.55f) - gap));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int available = viewport.width();
        if (available <= 0) available = getResources().getDisplayMetrics().widthPixels;
        int artwork = artworkSize(available - 2 * edgePadding(getContext()), dp(GAP_DP), dp(144), dp(200));
        cover.getLayoutParams().height = artwork;
        ((LayoutParams) play.getLayoutParams()).topMargin = artwork - dp(38);
        super.onMeasure(MeasureSpec.makeMeasureSpec(artwork + dp(GAP_DP), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(artwork + dp(METADATA_DP) + 2 * inset, MeasureSpec.EXACTLY));
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        bounds.set(getPaddingLeft(), inset, width - getPaddingRight(), height - inset);
        clip.reset();
        clip.addRoundRect(bounds, dp(RADIUS_DP), dp(RADIUS_DP), Path.Direction.CW);
    }

    static final long HOLD_MS = 1000;

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (!isFocused()) return super.dispatchKeyEvent(event);
        if (com.liskovsoft.sharedutils.helpers.KeyHelpers.isMenuKey(key) && optionsAction != null) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                cancelHold();
                optionsAction.run();
            }
            return true;
        }
        if (openAction == null || key != KeyEvent.KEYCODE_DPAD_CENTER
                && key != KeyEvent.KEYCODE_ENTER && key != KeyEvent.KEYCODE_NUMPAD_ENTER) {
            return super.dispatchKeyEvent(event);
        }
        if (event.isCanceled()) {
            cancelHold();
        } else if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0 && holdStart < 0) {
            heldKey = key;
            holdStart = android.os.SystemClock.uptimeMillis();
            triggered = false;
            if (playAction != null) {
                postDelayed(completeHold, HOLD_MS);
                play.invalidate();
            }
        } else if (event.getAction() == KeyEvent.ACTION_UP && holdStart >= 0 && key == heldKey) {
            boolean held = triggered || playAction != null
                    && reachedThreshold(holdStart, android.os.SystemClock.uptimeMillis());
            if (held && !triggered) finishHold();
            Runnable open = held ? null : openAction;
            cancelHold();
            if (open != null) open.run();
        }
        return true;
    }

    static boolean reachedThreshold(long start, long now) {
        return now - start >= HOLD_MS;
    }

    private void finishHold() {
        if (holdStart < 0 || triggered || !isFocused() || !isShown() || playAction == null) return;
        long elapsed = android.os.SystemClock.uptimeMillis() - holdStart;
        if (elapsed < HOLD_MS) {
            postDelayed(completeHold, HOLD_MS - elapsed);
            return;
        }
        triggered = true;
        play.invalidate();
        playAction.run();
    }

    void cancelHold() {
        removeCallbacks(completeHold);
        holdStart = -1;
        triggered = false;
        if (play != null) play.invalidate();
    }

    private void drawPlay(Canvas canvas, float x, float y) {
        playPaint.setStyle(Paint.Style.FILL);
        playPaint.setColor(0xd0202631);
        canvas.drawCircle(x, y, dp(15), playPaint);
        playPaint.setColor(Color.WHITE);
        triangle.reset();
        triangle.moveTo(x - dp(3), y - dp(5));
        triangle.lineTo(x + dp(5), y);
        triangle.lineTo(x - dp(3), y + dp(5));
        triangle.close();
        canvas.drawPath(triangle, playPaint);
        if (holdStart < 0) return;
        float time = Math.min(1f, (android.os.SystemClock.uptimeMillis() - holdStart) / (float) HOLD_MS);
        float eased = time * time * (3f - 2f * time);
        playPaint.setStyle(Paint.Style.STROKE);
        playPaint.setStrokeWidth(dp(1));
        playPaint.setColor(0xfff7e6c8);
        float radius = dp(14);
        progressBounds.set(x - radius, y - radius, x + radius, y + radius);
        canvas.drawArc(progressBounds, -90, 360 * eased, false, playPaint);
        if (time < 1f) play.postInvalidateOnAnimation();
    }

    @Override protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility != VISIBLE && completeHold != null) cancelHold();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused && completeHold != null) cancelHold();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && completeHold != null) cancelHold();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(hasFocus() ? 0xff333d4c : placeholder ? 0x50202631 : 0xff202631);
        canvas.drawRoundRect(bounds, dp(RADIUS_DP), dp(RADIUS_DP), paint);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        canvas.clipPath(clip);
        super.dispatchDraw(canvas);
        paint.setColor(0x66bac4d2);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setPathEffect(placeholder ? dashes : null);
        canvas.drawRoundRect(bounds, dp(RADIUS_DP), dp(RADIUS_DP), paint);
        canvas.restoreToCount(save);
        glow.draw(canvas, bounds.left, bounds.top, bounds.right, bounds.bottom, transition.opacity(), hasFocus());
    }

    @Override protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        if (!focused && completeHold != null) cancelHold();
        if (transition != null) updateFocus();
    }

    private void updateFocus() {
        transition.setFocused(hasFocus());
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        transition.reset(hasFocus());
    }

    @Override protected void onDetachedFromWindow() {
        cancelHold();
        transition.reset(false);
        super.onDetachedFromWindow();
    }

    private TextView label(int size, int color) {
        TextView view = new TextView(getContext());
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private int dp(int value) {
        return Math.round(density * value);
    }
}
