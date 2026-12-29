package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.junit.Test;

import java.lang.reflect.Proxy;

import static org.junit.Assert.*;

public class SavedDurationTest {
    @Test public void onlyCurrentFiniteTrackMetadataIsEligible() {
        Video current = Video.from("current");
        assertTrue(SavedDuration.matchesMetadata(current, metadata("current", false)));
        assertFalse(SavedDuration.matchesMetadata(current, metadata("previous", false)));
        assertFalse(SavedDuration.matchesMetadata(current, metadata("current", true)));
        current.isLive = true;
        assertFalse(SavedDuration.matchesMetadata(current, metadata("current", false)));
        assertFalse(SavedDuration.isFinite(Long.MAX_VALUE));
        assertFalse(SavedDuration.isFinite(-9223372036854775807L));
    }

    @Test public void usesClockBadgesOnlyWhenNumericMetadataIsMissing() {
        Video known = Video.fromLocalFavorite("one", null, null, null, 65_000);
        known.badge = "3:14";
        assertEquals(65_000, SavedDuration.forStorage(known));
        Video missing = Video.from("two");
        missing.badge = "1:02:03";
        assertEquals(3_723_000, SavedDuration.forStorage(missing));
        missing.badge = "LIVE";
        assertEquals(-1, SavedDuration.forStorage(missing));
        missing.badge = "10:00";
        missing.isUpcoming = true;
        assertEquals(-1, SavedDuration.forStorage(missing));
    }

    private static MediaItemMetadata metadata(String id, boolean live) {
        return (MediaItemMetadata) Proxy.newProxyInstance(MediaItemMetadata.class.getClassLoader(),
                new Class<?>[]{MediaItemMetadata.class}, (proxy, method, args) -> {
                    if ("getVideoId".equals(method.getName())) return id;
                    return "isLive".equals(method.getName()) && live;
                });
    }
}
