package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, application = android.app.Application.class)
public class TikTokUpNextArtworkTest {
    @Test
    public void bindsOnlyTheCurrentQueueEntryAndIgnoresStaleCallbacks() {
        List<String> urls = new ArrayList<>();
        List<TikTokUpNextArtwork.Result> pending = new ArrayList<>();
        Drawable[] displayed = {null};
        TikTokUpNextArtwork artwork = new TikTokUpNextArtwork(drawable -> displayed[0] = drawable,
                new TikTokUpNextArtwork.Images() {
                    @Override public void clear() {}
                    @Override public void load(String url, TikTokUpNextArtwork.Result result) {
                        urls.add(url);
                        pending.add(result);
                    }
                });
        List<TikTokInbox.Entry> posts = Arrays.asList(post("123"), post("124"), post("125"));
        TikTokSequence<String> sequence = new TikTokSequence<>();
        sequence.setSource(Arrays.asList("123", "124", "125"), "123");

        String next = sequence.adjacent("123", 1, true);
        assertEquals("124", next);
        artwork.bind(find(posts, next));
        artwork.bind(find(posts, next));
        assertEquals(Arrays.asList(url("124")), urls);
        assertNull(displayed[0]);
        sequence.cycleRepeat();
        String wrapped = sequence.adjacent("125", 1, true);
        assertEquals("123", wrapped);
        artwork.bind(find(posts, wrapped));
        Drawable currentImage = new ColorDrawable(Color.CYAN);
        pending.get(1).show(currentImage);
        pending.get(0).show(new ColorDrawable(Color.RED));
        assertSame(currentImage, displayed[0]);

        sequence.toggleShuffle("123");
        String shuffled = sequence.adjacent("123", 1, true);
        artwork.bind(find(posts, shuffled));
        assertEquals(url(shuffled), urls.get(2));
        assertNull(displayed[0]);
        pending.get(2).show(null);
        assertNull(displayed[0]);

        artwork.bind(new TikTokInbox.Entry("126", "creator", 0, null, null, null));
        assertEquals(3, urls.size());
        assertNull(displayed[0]);
        pending.get(2).show(currentImage);
        assertNull(displayed[0]);

        artwork.bind(new TikTokInbox.Entry("127", "creator", 0, null, null, "http://cdn.tiktokcdn.com/127"));
        assertEquals(3, urls.size());
    }

    @Test
    public void diagnosticsReportHttpStatusWithoutExceptionMessages() {
        com.bumptech.glide.load.HttpException http =
                new com.bumptech.glide.load.HttpException("private-signed-query", 403);
        assertEquals("http=403", TikTokUpNextArtwork.failureCategory(
                new com.bumptech.glide.load.engine.GlideException("sensitive model", http)));
        assertEquals("transport-or-decode", TikTokUpNextArtwork.failureCategory(null));
    }

    private static TikTokInbox.Entry post(String id) {
        return new TikTokInbox.Entry(id, "creator", 0, null, null, url(id));
    }

    private static String url(String id) {
        return "https://cdn.tiktokcdn.com/" + id;
    }

    private static TikTokInbox.Entry find(List<TikTokInbox.Entry> posts, String id) {
        for (TikTokInbox.Entry entry : posts) {
            if (entry.id.equals(id)) return entry;
        }
        throw new AssertionError(id);
    }
}
