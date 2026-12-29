package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.app.Activity;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class VinylDustTest {
    @Test public void stoppingEmissionLeavesMovingParticlesUntilTheyExpire() {
        VinylDust.Field field = new VinylDust.Field();
        field.retarget(true);
        step(field, VinylDust.Field.RAMP_MS);
        assertEquals(1, field.level(), 0);
        assertTrue(field.activeCount() > 0);
        float prior = field.progress(0);

        field.retarget(false);
        step(field, VinylDust.Field.RAMP_MS);
        assertEquals(0, field.level(), 0);
        assertTrue(field.activeCount() > 0);
        assertTrue(field.progress(0) > prior);
        int survivors = field.activeCount();
        step(field, 1000);
        assertEquals(survivors, field.activeCount());
        step(field, VinylDust.Field.LIFETIME_MS);
        assertEquals(0, field.activeCount());
        assertFalse(field.hasWork());

        field.retarget(true);
        step(field, 90);
        assertTrue(field.level() > 0 && field.level() < .3);
        assertTrue(field.activeCount() < survivors);
        step(field, VinylDust.Field.RAMP_MS);
        assertTrue(field.activeCount() > 0);
        assertEquals(1, field.level(), 0);
    }

    @Test public void reversingRampIsContinuousAndPreservesParticleAges() {
        VinylDust.Field field = new VinylDust.Field();
        field.retarget(true);
        step(field, 500);
        double rate = field.level();
        float age = field.progress(0);
        field.retarget(false);
        assertEquals(rate, field.level(), 0);
        step(field, 180);
        assertTrue(field.level() < rate);
        rate = field.level();
        field.retarget(true);
        assertEquals(rate, field.level(), 0);
        step(field, 180);
        assertTrue(field.level() > rate);
        assertTrue(field.progress(0) > age);
    }

    @Test public void hiddenAndDetachedRendererImmediatelyStopsAndClearsWork() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        android.widget.FrameLayout frame = new android.widget.FrameLayout(activity);
        activity.setContentView(frame);
        VinylDust dust = new VinylDust(activity);
        frame.addView(dust);
        assertTrue(dust.isAttachedToWindow());
        // The SDK 27 shadow attaches the decor before reporting a visible window.
        Object window = ReflectionHelpers.getField(dust, "mAttachInfo");
        ReflectionHelpers.setField(window, "mWindowVisibility", View.VISIBLE);
        dust.setPalette(new int[]{0xffff7777, 0xff7777ff, 0xff77ff77});
        dust.setMotion(true, true);
        assertTrue(ReflectionHelpers.<Boolean>getField(dust, "scheduled"));
        VinylDust.Field field = ReflectionHelpers.getField(dust, "field");
        step(field, 850);
        assertTrue(field.activeCount() > 0);
        dust.setVisibility(View.INVISIBLE);
        assertFalse(field.hasWork());
        assertFalse(ReflectionHelpers.<Boolean>getField(dust, "scheduled"));
        dust.setVisibility(View.VISIBLE);
        assertTrue(ReflectionHelpers.<Boolean>getField(dust, "scheduled"));
        step(field, 850);
        assertTrue(field.activeCount() > 0);
        frame.removeView(dust);
        assertFalse(field.hasWork());
        assertFalse(ReflectionHelpers.<Boolean>getField(dust, "scheduled"));
    }

    private static void step(VinylDust.Field field, int time) {
        while (time > 0) {
            int dt = Math.min(time, 50);
            field.advance(dt);
            time -= dt;
        }
    }
}
