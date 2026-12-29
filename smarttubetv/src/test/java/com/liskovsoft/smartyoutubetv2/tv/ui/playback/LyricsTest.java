package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.app.Application;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27, manifest = Config.NONE, application = Application.class)
public class LyricsTest {
    private final Lyrics.Query query = new Lyrics.Query("Band - Blue Sky (Official Music Video)", "Uploader", "", 180);

    private JSONObject record() throws Exception {
        return new JSONObject().put("id", 1).put("artistName", "Band").put("duration", 180)
                .put("trackName", "Blue Sky").put("syncedLyrics", "[00:01]Sun");
    }

    @Test public void onlyTrailingAnnotationsAreRemoved() {
        assertEquals("Band", query.artist);
        assertEquals("Blue Sky", query.title);
        for (String label : new String[]{"Sped Up", "Slowed + Reverb", "Bass Boosted", "Official Audio",
                "Lyrics", "Remastered 2020"}) assertEquals("Song (Part Two)", Lyrics.clean("Song (Part Two) [" + label + "]"));
        assertEquals("Reverb", Lyrics.clean("Reverb"));
        assertEquals("Lyrics for You", Lyrics.clean("Lyrics for You"));
        assertEquals("Home - Part II", Lyrics.clean("Home - Part II"));
        assertEquals("Home", new Lyrics.Query("Home - Lyrics", "Band - Topic", "", 150).title);
    }

    @Test public void rankAndReject() throws Exception {
        JSONObject near = record().put("trackName", "Blue-Sky (Remastered)").put("duration", 181).put("id", 2);
        assertEquals(2, query.choose(new JSONArray().put(near)).record);
        assertEquals(1, query.choose(new JSONArray().put(near).put(record())).record);
        assertSame(Lyrics.MISSING, query.choose(new JSONArray().put(record().put("artistName", "Uploader"))
                .put(record().put("duration", 202)).put(record().put("trackName", "Blue Sky (Slowed)"))
                .put(record().put("trackName", "Blue Skies"))));
        assertSame(Lyrics.UNSYNCED, query.choose(new JSONArray().put(record().put("duration", 184))));
    }

    @Test public void availability() throws Exception {
        JSONObject empty = record().put("syncedLyrics", JSONObject.NULL);
        assertSame(Lyrics.MISSING, query.choose(new JSONArray().put(empty)));
        assertSame(Lyrics.UNSYNCED, query.choose(new JSONArray().put(empty.put("plainLyrics", "Sun"))));
        assertSame(Lyrics.INSTRUMENTAL, query.choose(new JSONArray().put(empty.put("instrumental", true))));
    }

    @Test public void lrcIntervalsAndMediaClock() {
        Lyrics lines = Lyrics.parse("[offset:+100]\n[01:02.345][00:01.2]光\n[00:02.30]\n[00:90]bad\n[00:01.2]duplicate\n[00:04]Sky");
        assertEquals(4, lines.lines.size());
        assertEquals("光", lines.lines.get(0));
        assertEquals("", lines.lines.get(1));
        assertEquals(-1, lines.at(1099));
        assertEquals(0, lines.at(1100));
        assertEquals(1, lines.at(2200));
        assertEquals(3, lines.at(62245));
        assertEquals(0, lines.at(1200));
        assertEquals(0, lines.at(1200)); // stalled engine during pause or buffering
        assertEquals(2, lines.at(4000)); // faster engine advances media time directly
        assertEquals(-1, lines.at(0));
        assertSame(Lyrics.UNSYNCED, Lyrics.parse("[offset:bad]\n[999999999:00]oops\n[00:99]invalid"));
    }

    @Test public void negativeCacheSurvivesQuickReopenAndExpires() {
        AtomicInteger calls = new AtomicInteger();
        LyricsStore store = new LyricsStore(Runnable::run, (q, id) -> {
            calls.incrementAndGet();
            return Lyrics.MISSING;
        });
        for (int i = 0; i < 2; i++) {
            assertSame(Lyrics.MISSING, store.current("missing", "Song", "Band", 180000));
            store.reset();
        }
        assertEquals(1, calls.get());
        android.os.SystemClock.sleep(121000);
        store.current("missing", "Song", "Band", 180000);
        assertEquals(2, calls.get());
    }

    @Test public void coalesceCacheEvictAndDiscardOldTrack() {
        ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        AtomicInteger calls = new AtomicInteger();
        LyricsStore store = new LyricsStore(tasks::add, (q, id) -> {
            calls.incrementAndGet();
            return Lyrics.parse("[00:00]" + id);
        });
        for (int i = 0; i < 5; i++) store.current("a", "Song", "Band", 180000);
        assertEquals(1, tasks.size());
        tasks.remove().run();
        store.reset();
        store.current("a", "Song", "Band", 180000);
        tasks.remove().run();
        assertEquals(1, calls.get());
        store.current("b", "Song", "Band", 180000);
        store.accept(new LyricsStore.Entry("a", Lyrics.INSTRUMENTAL));
        assertSame(Lyrics.LOADING, store.current("b", "Song", "Band", 180000));
        tasks.remove().run();
        assertEquals("b", store.current("b", "Song", "Band", 180000).lines.get(0));
        for (int i = 0; i < 12; i++) {
            store.current("track" + i, "Song", "Band", 180000);
            tasks.remove().run();
        }
        store.current("a", "Song", "Band", 180000);
        tasks.remove().run();
        assertEquals(15, calls.get());
    }
}
