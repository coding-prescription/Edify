package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.view.ViewGroup;

import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.Presenter;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class LocalLikesMetadataRowsTest {
    @Test public void durationRepairKeepsUnchangedRowsBoundAndOnlyRebindsTheChangedSong() {
        VideoGroupObjectAdapter adapter = new VideoGroupObjectAdapter(new Presenter() {
            @Override public ViewHolder onCreateViewHolder(ViewGroup parent) { throw new AssertionError(); }
            @Override public void onBindViewHolder(ViewHolder holder, Object item) {}
            @Override public void onUnbindViewHolder(ViewHolder holder) {}
        });
        Video first = song("first", -1);
        Video second = song("second", 20_000);
        adapter.add(VideoGroup.from(Arrays.asList(first, second)));
        AtomicInteger notifications = new AtomicInteger();
        adapter.registerObserver(new ObjectAdapter.DataObserver() {
            @Override public void onItemRangeChanged(int positionStart, int itemCount) {
                assertEquals(0, positionStart);
                assertEquals(1, itemCount);
                notifications.incrementAndGet();
            }
        });

        VideoGroup updated = VideoGroup.from(Arrays.asList(song("first", 60_000), song("second", 20_000)));
        assertTrue(adapter.updateLocalLibraryMetadata(updated));
        assertEquals(1, notifications.get());
        assertSame(second, adapter.get(1));
        assertSame(updated, second.getGroup());
        assertEquals(60_000, ((Video) adapter.get(0)).getDurationMs());
        assertFalse(adapter.updateLocalLibraryMetadata(VideoGroup.from(Arrays.asList(second, first))));
    }

    private static Video song(String id, long duration) {
        return Video.fromLocalFavorite(id, id, null, null, duration);
    }
}
