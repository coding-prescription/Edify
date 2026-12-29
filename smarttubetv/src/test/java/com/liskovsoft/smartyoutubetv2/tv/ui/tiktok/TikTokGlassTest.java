package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, application = android.app.Application.class)
public class TikTokGlassTest {
    @Test
    public void onlySelectedMiniTransportUsesTheBlueRim() {
        Context context = RuntimeEnvironment.getApplication();
        TikTokGlass button = new TikTokGlass(context, false);
        button.setBounds(0, 0, 100, 42);
        button.setBlue(true);
        button.setState(new int[] {android.R.attr.state_focused, android.R.attr.state_enabled});
        OutlineCanvas normal = new OutlineCanvas();
        button.draw(normal);
        assertEquals(2, normal.accentStrokes);
        assertEquals(normal.width, normal.height, .1f);
        button.setState(new int[] {android.R.attr.state_selected, android.R.attr.state_enabled});
        OutlineCanvas active = new OutlineCanvas();
        button.draw(active);
        assertEquals(0, active.accentStrokes);
        assertEquals(0x008bb5ff, active.strokeColor & 0x00ffffff);
    }

    @Test
    public void progressPaintsOnlyItsFilledLength() {
        Context context = RuntimeEnvironment.getApplication();
        TikTokProgressFill fill = new TikTokProgressFill(context, true);
        fill.setBounds(0, 0, 200, 12);
        OutlineCanvas empty = new OutlineCanvas();
        fill.draw(empty);
        assertEquals(0, empty.accentFills);
        fill.setLevel(4000);
        OutlineCanvas partial = new OutlineCanvas();
        fill.draw(partial);
        assertEquals(2, partial.accentFills);
        assertEquals(80, partial.width, .1f);
    }

    private static class OutlineCanvas extends Canvas {
        int accentStrokes;
        int accentFills;
        int strokeColor;
        float width;
        float height;

        @Override public void drawRoundRect(RectF rect, float rx, float ry, Paint paint) {
            if (paint.getStyle() == Paint.Style.STROKE) {
                strokeColor = paint.getColor();
                if (paint.getShader() != null) accentStrokes++;
                width = rect.width();
                height = rect.height();
            } else if (paint.getShader() != null) {
                accentFills++;
                width = rect.width();
            }
        }
    }
}
