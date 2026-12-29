package com.liskovsoft.smartyoutubetv2.common.app.models.playback.service;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class HistoryRestoreTest {
    @Test public void detachedLoadCannotReplaceActivePlaybackOrAnotherProfile() {
        File a = new File("a"), b = new File("b");
        assertTrue(VideoStateService.canAdopt(false, a, a));
        assertFalse(VideoStateService.canAdopt(true, a, a));
        assertFalse(VideoStateService.canAdopt(false, a, b));
    }

    @Test public void preservesOrderLatestPositionDurationAndSpeed() {
        String raw = "one&sf;10&sf;100&sf;1.0&si;two&sf;20&sf;200&sf;1.0&si;one&sf;40&sf;100&sf;1.25";
        VideoStateService.Snapshot snapshot = VideoStateService.decode(Helpers.mergeData(raw, true), 50);
        List<State> states = new ArrayList<>(snapshot.ordered.values());
        assertTrue(snapshot.broken);
        assertEquals(2, states.size());
        assertEquals("two", states.get(0).video.videoId);
        assertEquals("one", states.get(1).video.videoId);
        assertEquals(40, states.get(1).positionMs);
        assertEquals(100, states.get(1).durationMs);
        assertEquals(1.25f, states.get(1).speed, 0);
        assertEquals(40, State.from(states.get(1).toString()).positionMs);
    }

    @Test public void matchesPreviousLruAtCapacity() {
        List<State> old = Helpers.createSafeLRUList(50);
        StringBuilder data = new StringBuilder();
        for (int i = 0; i < 120; i++) {
            String row = "id" + (i % 57) + "&sf;" + i + "&sf;200&sf;1";
            if (i > 0) data.append("&si;");
            data.append(row);
            old.add(State.from(row));
        }
        assertEquals(old, new ArrayList<>(VideoStateService.decode(data.toString(), 50).ordered.values()));
        assertTrue(VideoStateService.decode(null, 50).ordered.isEmpty());
    }
}
