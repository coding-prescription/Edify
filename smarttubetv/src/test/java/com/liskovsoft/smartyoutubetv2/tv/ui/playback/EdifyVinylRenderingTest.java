package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ObjectAnimator;
import android.app.Application;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.widget.TextView;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27, manifest = Config.NONE, application = Application.class)
public class EdifyVinylRenderingTest {
    @Test public void dustUsesThreeThumbnailSwatchesAndSkipsMissingArtwork() {
        assertNull(new EdifyVinylArtwork(null).dust);
        assertNull(VinylDust.palette(new int[]{0, 0}));
        int[] colors = VinylDust.palette(new int[]{0xffff2222, 0xffff2222, 0xff22ff22, 0xff2222ff});
        assertEquals(3, colors.length);
        java.util.Set<Integer> channels = new java.util.HashSet<>();
        for (int c : colors) {
            int r = android.graphics.Color.red(c), g = android.graphics.Color.green(c), b = android.graphics.Color.blue(c);
            channels.add(r > g && r > b ? 0 : g > b ? 1 : 2);
        }
        assertEquals(3, channels.size());
        int[] flat = VinylDust.palette(new int[]{0xff111111});
        assertEquals(3, flat.length);
        assertTrue(flat[0] != flat[1] && flat[1] != flat[2] && flat[0] != flat[2]);
    }

    @Test public void cachedGroovesAndStationaryReflectionsAreSharedAcrossLabels() {
        EdifyVinylArtwork first = new EdifyVinylArtwork(null);
        EdifyVinylArtwork second = new EdifyVinylArtwork(null);
        assertNotSame(first.record, second.record);
        assertSame(EdifyVinylArtwork.grooveTexture(), EdifyVinylArtwork.grooveTexture());
        assertSame(EdifyVinylArtwork.reflections(), EdifyVinylArtwork.reflections());
        assertEquals(first.record.getWidth(), EdifyVinylArtwork.grooveTexture().getWidth());
    }

    @Test public void stationarySheenHasSoftStraightDiagonalsAndClearLabelAndRim() {
        Bitmap sheen = EdifyVinylArtwork.reflections();
        assertEquals(0, sheen.getPixel(128, 128) >>> 24);
        assertEquals(0, sheen.getPixel(218, 218) >>> 24);
        for (int x : new int[]{170, 186, 204}) {
            int peak = sheen.getPixel(x, x) >>> 24;
            assertTrue(peak > 25 && peak < 55);
            assertEquals(peak, sheen.getPixel(x + 1, x - 1) >>> 24, 1);
            assertTrue((sheen.getPixel(x + 10, x - 10) >>> 24) < peak);
            assertTrue((sheen.getPixel(x, 255 - x) >>> 24) > peak);
        }
    }

    @Test public void backgroundTogglePersistsAndStopsDrift() {
        Application app = RuntimeEnvironment.getApplication();
        EdifyVinylBackdrop backdrop = new EdifyVinylBackdrop(app);
        backdrop.setImageBitmap(Bitmap.createBitmap(48, 27, Bitmap.Config.ARGB_8888));
        ValueAnimator drift = ReflectionHelpers.getField(backdrop, "drift");
        backdrop.updateMotion(true);
        TextView button = new AnimatedBackgroundButton(app);
        View sound = new View(app);
        View speed = new View(app);
        button.setId(10);
        sound.setId(11);
        EdifyVinylPlayer.bindBackground(backdrop, button, sound, speed);
        assertEquals(10, sound.getNextFocusDownId());
        assertEquals(10, speed.getNextFocusDownId());
        assertEquals(11, button.getNextFocusUpId());
        assertEquals(app.getString(com.liskovsoft.smartyoutubetv2.tv.R.string.edify_animated_background), button.getText());
        assertTrue(ReflectionHelpers.<Boolean>getField(button, "checked"));
        button.performClick();
        assertEquals(View.GONE, backdrop.getVisibility());
        assertFalse(drift.isStarted());
        backdrop.updateMotion(true);
        assertFalse(drift.isStarted());
        button.setText("");
        EdifyVinylPlayer.bindBackground(backdrop, button, sound, speed);
        assertEquals(app.getString(com.liskovsoft.smartyoutubetv2.tv.R.string.edify_animated_background), button.getText());
        assertFalse(ReflectionHelpers.<Boolean>getField(button, "checked"));
        button.performClick();
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        assertTrue(drift.isStarted());
        backdrop.updateMotion(false);
    }

    @Test public void backdropDriftStaysWithinOverscanAndStopsWhenHidden() {
        EdifyVinylBackdrop view = new EdifyVinylBackdrop(RuntimeEnvironment.getApplication());
        view.layout(0, 0, 1000, 600);
        ValueAnimator drift = ReflectionHelpers.getField(view, "drift");
        view.updateMotion(true);
        assertFalse(drift.isStarted());
        Bitmap image = EdifyVinylBackdrop.blur(Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888));
        assertEquals(48, image.getWidth());
        assertEquals(27, image.getHeight());
        view.setImageBitmap(image);
        assertEquals(.27f, view.getAlpha(), .001f);
        view.updateMotion(true);
        assertTrue(drift.isStarted());
        assertEquals(25000, drift.getDuration());
        drift.setCurrentPlayTime(6250);
        assertEquals(31.25f, view.getTranslationX(), .1f);
        for (int ms = 0; ms <= 25000; ms += 100) {
            drift.setCurrentPlayTime(ms);
            assertEquals(view.getScaleX(), view.getScaleY(), 0);
            assertTrue(Math.abs(view.getTranslationX()) < view.getWidth() * (view.getScaleX() - 1) / 2);
            assertTrue(Math.abs(view.getTranslationY()) < view.getHeight() * (view.getScaleY() - 1) / 2);
        }
        assertEquals(1.0865f, view.getScaleX(), .001f);
        assertEquals(0, view.getTranslationX(), .01f);
        assertEquals(0, view.getTranslationY(), .01f);
        drift.setCurrentPlayTime(12500);
        assertEquals(1.1615f, view.getScaleX(), .001f);
        view.updateMotion(false);
        assertFalse(drift.isStarted());
        assertEquals(0, view.getTranslationX(), 0);
    }

    @Test public void pausesAtCurrentAngleAndResumesFromThatAngle() {
        View record = new View(RuntimeEnvironment.getApplication());
        EdifyVinylRotation rotation = new EdifyVinylRotation();
        rotation.update(record, true);
        ObjectAnimator first = ReflectionHelpers.getField(rotation, "animation");
        rotation.update(record, true);
        assertSame(first, ReflectionHelpers.getField(rotation, "animation"));
        record.setRotation(73f);
        rotation.update(record, false);
        assertEquals(73f, record.getRotation(), 0);
        assertNull(ReflectionHelpers.getField(rotation, "animation"));
        rotation.update(record, true);
        ObjectAnimator resumed = ReflectionHelpers.getField(rotation, "animation");
        assertNotSame(first, resumed);
        resumed.setCurrentPlayTime(0);
        assertEquals(73f, record.getRotation(), .01f);
    }
}
