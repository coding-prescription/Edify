package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import static org.junit.Assert.*;

public class EdifyFocusGlowRenderingTest {
    @Test public void outlineIsOpaqueAndGlowFeathersOnAllFourSides() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        float density = context.getResources().getDisplayMetrics().density;
        int size = Math.round(120 * density);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new EdifyFocusGlow(context, 10).draw(new Canvas(bitmap),
                20 * density, 20 * density, 100 * density, 100 * density);
        for (int side = 0; side < 4; side++) {
            assertTrue(alpha(bitmap, density, side, 21) > 235);
            int near = alpha(bitmap, density, side, 19);
            int far = alpha(bitmap, density, side, 15);
            assertTrue(near > far);
            assertTrue(far > 0);
            assertEquals(0, alpha(bitmap, density, side, 12));
        }
        assertEquals(0, Color.alpha(bitmap.getPixel(Math.round(13 * density), Math.round(13 * density))));
        bitmap.recycle();
    }

    private static int alpha(Bitmap bitmap, float density, int side, int distance) {
        int near = Math.round(distance * density);
        int center = bitmap.getWidth() / 2;
        int opposite = bitmap.getWidth() - 1 - near;
        switch (side) {
            case 0: return Color.alpha(bitmap.getPixel(near, center));
            case 1: return Color.alpha(bitmap.getPixel(center, near));
            case 2: return Color.alpha(bitmap.getPixel(opposite, center));
            default: return Color.alpha(bitmap.getPixel(center, opposite));
        }
    }
}
