package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.app.Activity;
import android.app.Application;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.VerticalGridPresenter;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.util.ReflectionHelpers;

import java.util.Arrays;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27, application = Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class LikesReorderTest {
    @Test public void heldOkMovesTheSameSongAndBackRestoresTheUntouchedQueue() {
        org.robolectric.android.controller.ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        Activity host = controller.get();
        LocalLikesFragment fragment = new LocalLikesFragment();
        VideoGroupObjectAdapter adapter = new VideoGroupObjectAdapter(new Presenter() {
            @Override public ViewHolder onCreateViewHolder(ViewGroup parent) {
                FrameLayout row = new FrameLayout(host);
                row.setId(R.id.edify_local_song);
                row.setFocusableInTouchMode(true);
                row.setLayoutParams(new ViewGroup.LayoutParams(-1, 64));
                View heart = new View(host);
                heart.setId(R.id.edify_local_heart);
                row.addView(heart);
                return new ViewHolder(row);
            }
            @Override public void onBindViewHolder(ViewHolder holder, Object item) {
                holder.view.findViewById(R.id.edify_local_heart).setTag(((Video) item).videoId);
            }
            @Override public void onUnbindViewHolder(ViewHolder holder) {}
        });
        Video a = Video.fromLocalFavorite("a", "Same", null, null, -1);
        Video b = Video.fromLocalFavorite("b", "Same", null, null, -1);
        Video c = Video.fromLocalFavorite("c", "Same", null, null, -1);
        VideoGroup source = VideoGroup.from(Arrays.asList(a, b, c));
        adapter.add(source);
        fragment.setAdapter(adapter);
        VerticalGridPresenter presenter = fragment.createGridPresenter();
        presenter.setNumberOfColumns(1);
        VerticalGridPresenter.ViewHolder holder = presenter.onCreateViewHolder(new FrameLayout(host));
        ReflectionHelpers.setField(fragment, "mGridViewHolder", holder);
        ReflectionHelpers.setField(fragment, "summary", new TextView(host));
        presenter.onBindViewHolder(holder, adapter);
        VerticalGridView grid = holder.getGridView();
        host.setContentView(grid);
        layout(grid);
        controller.windowFocusChanged(true);
        assertTrue(grid.hasWindowFocus());
        assertTrue(grid.getChildAt(0).requestFocus());
        assertTrue(grid.dispatchKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0)));
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(900));
        assertEquals("a", ReflectionHelpers.getField(fragment, "movingId"));
        assertTrue(grid.dispatchKeyEvent(new KeyEvent(0, 1200, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0)));
        for (int i = 0; i < 6; i++) {
            assertTrue(grid.dispatchKeyEvent(new KeyEvent(1201, 1250 + i, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, i)));
            layout(grid);
        }
        assertSame(a, adapter.get(2));
        assertEquals(2, grid.getSelectedPosition());
        assertSame(a, source.getVideos().get(0));
        assertFalse(adapter.moveLike(2, 1, "b"));
        assertTrue(grid.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)));
        layout(grid);
        assertSame(a, adapter.get(1));
        assertTrue(fragment.cancelReorder());
        assertFalse(fragment.cancelReorder());
        assertSame(a, adapter.get(0));
        assertSame(b, adapter.get(1));
        assertSame(c, adapter.get(2));
    }

    private static void layout(View view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 720, 320);
    }
}
