package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.view.View;
import android.view.KeyEvent;
import android.os.SystemClock;
import android.widget.FrameLayout;
import androidx.test.rule.ActivityTestRule;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Rule;

import androidx.test.platform.app.InstrumentationRegistry;

import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Test;

import static org.junit.Assert.*;

public class EdifyPlaylistCardRenderingTest {
    @Rule public final ActivityTestRule<BrowseActivity> activity =
            new ActivityTestRule<>(BrowseActivity.class, false, false);

    @Test public void tapOpensAndHoldPlaysOnceWhileRebindingCancels() {
        BrowseActivity host = activity.launchActivity(null);
        AtomicInteger opened = new AtomicInteger();
        AtomicInteger played = new AtomicInteger();
        EdifyPlaylistGalleryCard[] card = new EdifyPlaylistGalleryCard[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            FrameLayout content = host.findViewById(android.R.id.content);
            card[0] = new EdifyPlaylistGalleryCard(host, () -> content.getWidth());
            content.addView(card[0]);
            card[0].bind(Video.from("a"), 2, opened::incrementAndGet, played::incrementAndGet, () -> {});
            assertTrue(card[0].requestFocus());
            send(card[0], KeyEvent.ACTION_DOWN, 0);
            send(card[0], KeyEvent.ACTION_UP, 0);
            assertEquals(1, opened.get());
            assertEquals(0, played.get());
            send(card[0], KeyEvent.ACTION_DOWN, 0);
            send(card[0], KeyEvent.ACTION_DOWN, 1);
        });
        SystemClock.sleep(1200);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            send(card[0], KeyEvent.ACTION_DOWN, 3);
            send(card[0], KeyEvent.ACTION_UP, 0);
            assertEquals(1, opened.get());
            assertEquals(1, played.get());
            send(card[0], KeyEvent.ACTION_DOWN, 0);
            card[0].bindCreation();
        });
        SystemClock.sleep(1100);
        assertEquals(1, played.get());
    }

    private static void send(View card, int action, int repeat) {
        long now = SystemClock.uptimeMillis();
        card.dispatchKeyEvent(new KeyEvent(now, now, action, KeyEvent.KEYCODE_DPAD_CENTER, repeat));
    }

    @Test public void placeholderAndPlaylistShareBoundsAndArtworkIsSquare() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            float density = context.getResources().getDisplayMetrics().density;
            EdifyPlaylistGalleryCard tile = new EdifyPlaylistGalleryCard(context, () -> Math.round(960 * density));
            tile.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            int width = tile.getMeasuredWidth();
            int height = tile.getMeasuredHeight();
            assertEquals(tile.getChildAt(0).getMeasuredWidth(), tile.getChildAt(0).getMeasuredHeight(), 1);
            assertTrue(height > width);
            tile.bindCreation();
            tile.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            assertEquals(width, tile.getMeasuredWidth());
            assertEquals(height, tile.getMeasuredHeight());
            assertEquals(context.getString(R.string.edify_gallery_create_card), tile.getContentDescription());
            assertEquals(View.GONE, tile.getChildAt(2).getVisibility());
        });
    }
}
