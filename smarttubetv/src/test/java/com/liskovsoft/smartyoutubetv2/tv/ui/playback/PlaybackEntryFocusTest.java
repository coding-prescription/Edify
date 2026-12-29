package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class PlaybackEntryFocusTest {
    @Test public void waitsForVisibleControlThenLeavesNavigationAndOverlayFocusAlone() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout row = new LinearLayout(activity);
        Button play = new Button(activity) {
            @Override public boolean hasWindowFocus() { return true; }
        };
        Button other = new Button(activity);
        row.addView(other); row.addView(play);
        activity.setContentView(row);
        play.setFocusableInTouchMode(true); other.setFocusableInTouchMode(true);
        other.requestFocus(); play.setVisibility(View.INVISIBLE);
        PlaybackEntryFocus entry = new PlaybackEntryFocus(play);
        entry.arm(); entry.onPreDraw();
        assertTrue(other.isFocused());
        play.setVisibility(View.VISIBLE); entry.onPreDraw();
        assertTrue(play.isFocused());
        other.requestFocus(); entry.onPreDraw();
        assertTrue(other.isFocused());
        entry.arm(); entry.cancel(); entry.onPreDraw();
        assertTrue(other.isFocused());
    }
}
