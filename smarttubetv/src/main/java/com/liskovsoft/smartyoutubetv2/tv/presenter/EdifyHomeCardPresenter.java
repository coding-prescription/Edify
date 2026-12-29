package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.view.Gravity;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.youtubeapi.service.data.YouTubeMediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyFocusGlow;

import java.util.Objects;

public final class EdifyHomeCardPresenter extends LongClickPresenter {
    private static final float FOCUS_SCALE = 1.03f;

    @Override public ViewHolder onCreateViewHolder(ViewGroup parent) {
        Context context = parent.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        int viewport = parent.getWidth();
        if (viewport <= 0) viewport = context.getResources().getDisplayMetrics().widthPixels;
        int width = cardWidth(viewport, Math.round(16 * density), parent.getPaddingLeft() + parent.getPaddingRight());
        Card card = new Card(context, width);
        return new ViewHolder(card);
    }

    @Override public void onBindViewHolder(ViewHolder holder, Object item) {
        super.onBindViewHolder(holder, item);
        Card card = (Card) holder.view;
        Video video = (Video) item;
        card.title.setText(video.getTitle());
        boolean ordinary = ordinaryVideo(video);
        YouTubeMediaItem metadata = video.mediaItem instanceof YouTubeMediaItem
                ? (YouTubeMediaItem) video.mediaItem : null;
        String age = ordinary && metadata != null ? metadata.getCardPublicationAge() : null;
        CharSequence author = ordinary ? video.author : video.getSecondTitle();
        card.subtitle.setText(TextUtils.isEmpty(age) ? author : TextUtils.isEmpty(author)
                ? age : TextUtils.concat(author, "\n", age));
        CharSequence views = ordinary && !video.isLive && !video.isUpcoming && metadata != null
                ? metadata.getCardViewCountText() : null;
        card.views.setText(views);
        card.views.setVisibility(TextUtils.isEmpty(views) ? View.GONE : View.VISIBLE);
        FrameLayout.LayoutParams badgeParams = (FrameLayout.LayoutParams) card.badge.getLayoutParams();
        int gravity = Gravity.BOTTOM | (TextUtils.isEmpty(views) ? Gravity.END : Gravity.START);
        if (badgeParams.gravity != gravity) {
            badgeParams.gravity = gravity;
            card.badge.setLayoutParams(badgeParams);
        }
        String badge = thumbnailBadge(video, card.getContext());
        card.badge.setText(badge);
        card.badge.setVisibility(TextUtils.isEmpty(badge) ? Card.GONE : Card.VISIBLE);
        String imageUrl = video.getCardImageUrl();
        RequestBuilder<Drawable> image = imageRequest(card, imageUrl).placeholder(R.drawable.card_placeholder);
        if (video.cardImageUrl != null && !Objects.equals(video.cardImageUrl, imageUrl)) {
            image.error(imageRequest(card, video.cardImageUrl).error(R.drawable.card_placeholder));
        } else {
            image.error(R.drawable.card_placeholder);
        }
        image.into(card.image);
    }

    private static RequestBuilder<Drawable> imageRequest(Card card, String url) {
        return Glide.with(card).load(url).apply(ViewUtil.glideOptions())
                .override(card.imageWidth, card.imageHeight).centerCrop();
    }

    @Override public void onUnbindViewHolder(ViewHolder holder) {
        super.onUnbindViewHolder(holder);
        Card card = (Card) holder.view;
        Glide.with(card.getContext().getApplicationContext()).clear(card.image);
    }

    static String thumbnailBadge(Video video, Context context) {
        if (video.isLive) return context.getString(R.string.badge_live);
        if (video.isUpcoming) return video.badge;
        if (video.hasNewContent && !video.hasVideo()) return context.getString(R.string.badge_new_content);
        return durationBadge(video.badge, video.getDurationMs(), ordinaryVideo(video));
    }

    private static boolean ordinaryVideo(Video video) {
        String playlistId = video.getPlaylistId();
        boolean container = video.itemType == MediaItem.TYPE_PLAYLIST || video.isMix()
                || video.isBadgePlaylistInChannel() || (playlistId != null && playlistId.startsWith("RD"));
        return video.hasVideo() && !container;
    }

    static String durationBadge(String badge, long millis, boolean ordinaryVideo) {
        if (!ordinaryVideo) return null;
        String valid = badge != null && badge.matches("(?:[0-9]+:)?[0-9]+:[0-5][0-9]") ? badge : null;
        return VideoCardPresenter.durationBadge(valid, millis, true);
    }

    static int cardWidth(int viewport, int spacing, int contentInset) {
        return Math.max(1, Math.round((viewport - contentInset - 4 * spacing) / 4.5f));
    }

    static int focusGutter(int size, float density) {
        return (int) Math.ceil((size + 2 * EdifyFocusGlow.SPREAD_DP * density) * FOCUS_SCALE / 2 - size / 2f);
    }

    public static final class SecondaryText extends androidx.appcompat.widget.AppCompatTextView {
        private final Paint fade = new Paint();
        private int fadeHeight;

        public SecondaryText(Context context, android.util.AttributeSet attrs) {
            super(context, attrs);
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            fadeHeight = Math.min(height, (int) (8 * getResources().getDisplayMetrics().density));
            if (fadeHeight > 0) {
                fade.setShader(new LinearGradient(0, height - fadeHeight, 0, height,
                        0x00191D25, 0xFF191D25, Shader.TileMode.CLAMP));
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (fadeHeight > 0 && getLayout() != null && getLayout().getHeight() > getHeight()) {
                canvas.drawRect(0, getHeight() - fadeHeight, getWidth(), getHeight(), fade);
            }
        }
    }

    private static final class Card extends FrameLayout {
        private final ImageView image;
        private final TextView badge;
        private final TextView views;
        private final TextView title;
        private final TextView subtitle;
        private final FrameLayout surface;
        private final float density;
        final int imageWidth;
        final int imageHeight;

        Card(Context context, int width) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            imageWidth = width;
            imageHeight = width * 9 / 16;
            setFocusable(true);
            setClickable(true);
            View panel = LayoutInflater.from(context).inflate(R.layout.edify_glass_home_card, this, false);
            panel.setFocusable(false);
            panel.setClickable(false);
            if (android.os.Build.VERSION.SDK_INT >= 21) panel.setClipToOutline(true);
            int height = imageHeight + Math.round(57 * density);
            int horizontalGutter = focusGutter(width, density);
            int verticalGutter = focusGutter(height, density);
            EdifyFocusGlow glow = new EdifyFocusGlow(context, 12);
            int border = ContextCompat.getColor(context, R.color.edify_glass_border);
            LayoutParams lp = new LayoutParams(width, height);
            lp.setMargins(horizontalGutter, verticalGutter, horizontalGutter, verticalGutter);
            surface = new FrameLayout(context) {
                private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
                private final RectF bounds = new RectF();

                @Override protected void dispatchDraw(Canvas canvas) {
                    super.dispatchDraw(canvas);
                    float radius = 12 * density;
                    stroke.setStyle(Paint.Style.STROKE);
                    if (Card.this.isFocused()) {
                        glow.draw(canvas, 0, 0, getWidth(), getHeight());
                    } else {
                        drawBorder(canvas, .5f * density, density, radius, border);
                    }
                }

                private void drawBorder(Canvas canvas, float inset, float width, float radius, int color) {
                    bounds.set(inset, inset, getWidth() - inset, getHeight() - inset);
                    stroke.setStrokeWidth(width);
                    stroke.setColor(color);
                    canvas.drawRoundRect(bounds, radius - inset, radius - inset, stroke);
                }
            };
            surface.addView(panel, new LayoutParams(-1, -1));
            // The measured gutter contains the glow at the largest animation scale.
            setClipChildren(false);
            setClipToPadding(false);
            surface.setClipChildren(false);
            addView(surface, lp);
            image = panel.findViewById(R.id.edify_glass_card_image);
            ((View) image.getParent()).getLayoutParams().height = imageHeight;
            badge = panel.findViewById(R.id.edify_glass_card_badge);
            views = panel.findViewById(R.id.edify_glass_card_views);
            title = panel.findViewById(R.id.edify_glass_card_title);
            subtitle = panel.findViewById(R.id.edify_glass_card_subtitle);
        }

        @Override protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(focused, direction, previous);
            float scale = focused ? FOCUS_SCALE : 1f;
            if (surface != null) {
                surface.animate().scaleX(scale).scaleY(scale).setDuration(175).start();
                surface.invalidate();
            }
        }

    }
}
