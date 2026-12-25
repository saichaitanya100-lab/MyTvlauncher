package com.mytvlauncher.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

public final class ColorUtils {
    private ColorUtils() {}

    public static int extractAccent(Drawable drawable, int fallback) {
        if (drawable == null) return fallback;
        final int size = 16;
        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);

            float[] hsv = new float[3];
            long rSum = 0, gSum = 0, bSum = 0, weightSum = 0;
            int[] pixels = new int[size * size];
            bmp.getPixels(pixels, 0, size, 0, 0, size, size);
            for (int px : pixels) {
                int a = Color.alpha(px);
                if (a < 180) continue;
                int r = Color.red(px);
                int g = Color.green(px);
                int b = Color.blue(px);
                Color.RGBToHSV(r, g, b, hsv);
                float sat = hsv[1];
                float val = hsv[2];
                // Skip pure white/black/gray pixels when possible
                if (val < 0.14f || (val > 0.94f && sat < 0.12f)) continue;
                long w = 1 + (long) (sat * 12f);
                rSum += r * w;
                gSum += g * w;
                bSum += b * w;
                weightSum += w;
            }
            if (weightSum == 0) return fallback;
            int color = Color.rgb(
                    (int) (rSum / weightSum),
                    (int) (gSum / weightSum),
                    (int) (bSum / weightSum)
            );
            Color.colorToHSV(color, hsv);
            // Keep glow atmospheric & refined like tvOS
            hsv[1] = Math.min(0.75f, Math.max(0.28f, hsv[1]));
            hsv[2] = Math.min(0.62f, Math.max(0.28f, hsv[2]));
            return Color.HSVToColor(hsv);
        } catch (Throwable t) {
            return fallback;
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    public static int blend(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int a = (int) (Color.alpha(c1) * inv + Color.alpha(c2) * ratio);
        int r = (int) (Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = (int) (Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = (int) (Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.argb(a, r, g, b);
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int darken(int color, float factor) {
        return Color.argb(
                Color.alpha(color),
                Math.max(0, (int) (Color.red(color) * factor)),
                Math.max(0, (int) (Color.green(color) * factor)),
                Math.max(0, (int) (Color.blue(color) * factor))
        );
    }
}
