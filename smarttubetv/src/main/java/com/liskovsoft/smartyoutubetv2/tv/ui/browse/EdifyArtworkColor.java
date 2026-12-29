package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.graphics.Color;

/** Artwork palettes for the header and vinyl surfaces. */
public final class EdifyArtworkColor {
    static final int FALLBACK = 0xff252d3b;

    private EdifyArtworkColor() {}

    private static final int HUES = 24;

    /** Header palette. Weight colored area by visibility and group shades of the same hue. */
    static int[] headerPalette(int[] pixels) {
        float[] weight = new float[HUES];
        float[] saturation = new float[HUES];
        float[] value = new float[HUES];
        float[] hsv = new float[3];
        int visible = 0;
        float neutral = 0;
        for (int pixel : pixels) {
            int opacity = Color.alpha(pixel);
            if (opacity < 128) continue;
            visible++;
            Color.colorToHSV(pixel, hsv);
            neutral += hsv[2];
            if (hsv[1] < .16f || hsv[2] < .10f) continue;
            float strength = opacity / 255f * (.45f + .55f * hsv[1]) * (.45f + .55f * hsv[2]);
            float hue = hsv[0] * HUES / 360f;
            int bin = (int) hue;
            float fraction = hue - bin;
            addSwatch(weight, saturation, value, hsv, bin % HUES, strength * (1 - fraction));
            addSwatch(weight, saturation, value, hsv, (bin + 1) % HUES, strength * fraction);
        }
        if (visible == 0) return new int[]{0xe8252d3b, 0xd9252d3b};

        int primary = 0;
        int secondary = -1;
        for (int bin = 1; bin < HUES; bin++) {
            if (weight[bin] > weight[primary]) primary = bin;
        }
        if (weight[primary] < visible * .035f) {
            int grey = Math.round(34 + 39 * neutral / visible);
            return new int[]{0xe8000000 | grey * 0x010101, 0xd9000000 | (grey - 11) * 0x010101};
        }
        for (int bin = 0; bin < HUES; bin++) {
            int distance = Math.abs(bin - primary);
            if (Math.min(distance, HUES - distance) >= 3 && weight[bin] >= visible * .03f
                    && weight[bin] >= weight[primary] * .29f
                    && (secondary < 0 || weight[bin] > weight[secondary])) secondary = bin;
        }
        if (secondary < 0) secondary = primary;
        return new int[]{
                surface(primary, weight, saturation, value, hsv, true),
                surface(secondary, weight, saturation, value, hsv, false)
        };
    }

    private static void addSwatch(float[] weight, float[] saturation, float[] value,
                                  float[] hsv, int bin, float strength) {
        weight[bin] += strength;
        saturation[bin] += strength * hsv[1];
        value[bin] += strength * hsv[2];
    }

    private static int surface(int bin, float[] weight, float[] saturation, float[] value,
                               float[] hsv, boolean light) {
        hsv[0] = bin * 360f / HUES;
        hsv[1] = Math.min(.45f, saturation[bin] / weight[bin] * .64f);
        hsv[2] = (light ? .34f : .25f) + .14f * value[bin] / weight[bin];
        return Color.HSVToColor(light ? 232 : 217, hsv);
    }

    public static int[] samplePair(int[] pixels) {
        int first = sample(pixels);
        float[] primary = new float[3];
        float[] candidate = new float[3];
        Color.colorToHSV(first, primary);
        for (int i = 0; i < pixels.length; i += 4) {
            Color.colorToHSV(pixels[i], candidate);
            float distance = Math.abs(candidate[0] - primary[0]);
            if (candidate[1] < .28f || Math.min(distance, 360f - distance) < 45f) pixels[i] = 0;
        }
        return new int[]{first, sample(pixels)};
    }

    static int sample(int[] pixels) {
        int[] hits = new int[64];
        int[] red = new int[64];
        int[] green = new int[64];
        int[] blue = new int[64];
        int best = 0;
        for (int i = 0; i < pixels.length; i += 4) {
            int color = pixels[i];
            if (Color.alpha(color) < 128) continue;
            int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
            if (Math.max(r, Math.max(g, b)) < 22) continue;
            int bin = (r >> 6) * 16 + (g >> 6) * 4 + (b >> 6);
            red[bin] += r;
            green[bin] += g;
            blue[bin] += b;
            if (++hits[bin] > hits[best]) best = bin;
        }
        if (hits[best] == 0) return FALLBACK;
        float[] hsv = new float[3];
        Color.RGBToHSV(red[best] / hits[best], green[best] / hits[best], blue[best] / hits[best], hsv);
        hsv[1] = Math.min(hsv[1], .62f);
        hsv[2] = Math.max(.22f, Math.min(.34f, hsv[2] * .65f));
        return Color.HSVToColor(hsv);
    }
}
