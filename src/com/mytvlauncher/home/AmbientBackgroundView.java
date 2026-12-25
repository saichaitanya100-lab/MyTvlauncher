package com.mytvlauncher.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class AmbientBackgroundView extends View {
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint secondaryGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint prevBitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint scrimPaint = new Paint();

    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    private int baseTop = 0xFF0A0E17;
    private int baseBottom = 0xFF05070B;
    private int currentGlow = 0xFF284B8A;
    private int targetGlow = 0xFF284B8A;
    private int startGlow = 0xFF284B8A;
    private ValueAnimator colorAnimator;
    private ValueAnimator slideAnimator;
    private int themeId = Prefs.THEME_DYNAMIC;
    private int wallpaperDim = Prefs.DIM_MEDIUM;
    private Bitmap wallpaperBitmap;
    private Bitmap prevWallpaperBitmap;
    private float slideAlpha = 1f;

    public AmbientBackgroundView(Context context) {
        super(context);
        setWillNotDraw(false);
    }

    public void setWallpaperBitmap(Bitmap bmp, boolean crossfade) {
        if (crossfade && this.wallpaperBitmap != null && !this.wallpaperBitmap.isRecycled() && bmp != null) {
            this.prevWallpaperBitmap = this.wallpaperBitmap;
            this.wallpaperBitmap = bmp;
            this.slideAlpha = 0f;
            if (slideAnimator != null) slideAnimator.cancel();
            slideAnimator = ValueAnimator.ofFloat(0f, 1f);
            slideAnimator.setDuration(1100);
            slideAnimator.setInterpolator(new DecelerateInterpolator(1.4f));
            slideAnimator.addUpdateListener(a -> {
                slideAlpha = (float) a.getAnimatedValue();
                invalidate();
            });
            slideAnimator.start();
        } else {
            this.prevWallpaperBitmap = null;
            this.wallpaperBitmap = bmp;
            this.slideAlpha = 1f;
            invalidate();
        }
    }

    public void setWallpaperDim(int dimLevel) {
        this.wallpaperDim = dimLevel;
        invalidate();
    }

    public void setTheme(int themeId) {
        this.themeId = themeId;
        switch (themeId) {
            case Prefs.THEME_OBSIDIAN:
                baseTop = 0xFF14171F;
                baseBottom = 0xFF080A0E;
                animateToColor(0xFF334155);
                break;
            case Prefs.THEME_MIDNIGHT:
                baseTop = 0xFF0A1428;
                baseBottom = 0xFF040812;
                animateToColor(0xFF1D4ED8);
                break;
            case Prefs.THEME_AURORA:
                baseTop = 0xFF0B1C20;
                baseBottom = 0xFF050B0F;
                animateToColor(0xFF0F766E);
                break;
            case Prefs.THEME_SUNSET:
                baseTop = 0xFF1E1016;
                baseBottom = 0xFF090508;
                animateToColor(0xFF9F3A4D);
                break;
            case Prefs.THEME_PURE_BLACK:
                baseTop = 0xFF000000;
                baseBottom = 0xFF000000;
                animateToColor(0xFF000000);
                break;
            case Prefs.THEME_CUSTOM_PHOTO:
            case Prefs.THEME_SLIDESHOW:
            case Prefs.THEME_DYNAMIC:
            default:
                baseTop = 0xFF0B0E16;
                baseBottom = 0xFF05060A;
                break;
        }
        rebuildShaders(getWidth(), getHeight());
        invalidate();
    }

    public void setAccentColor(int color) {
        if (themeId != Prefs.THEME_DYNAMIC) return;
        animateToColor(color);
    }

    private void animateToColor(int newColor) {
        if (newColor == targetGlow) return;
        startGlow = currentGlow;
        targetGlow = newColor;
        if (colorAnimator != null) colorAnimator.cancel();
        colorAnimator = ValueAnimator.ofFloat(0f, 1f);
        colorAnimator.setDuration(420);
        colorAnimator.setInterpolator(new DecelerateInterpolator(1.6f));
        colorAnimator.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            currentGlow = ColorUtils.blend(startGlow, targetGlow, f);
            rebuildGlowShaders(getWidth(), getHeight());
            invalidate();
        });
        colorAnimator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildShaders(w, h);
    }

    private void rebuildShaders(int w, int h) {
        if (w <= 0 || h <= 0) return;
        basePaint.setShader(new LinearGradient(
                0, 0, 0, h,
                baseTop, baseBottom,
                Shader.TileMode.CLAMP
        ));
        vignettePaint.setShader(new LinearGradient(
                0, h * 0.36f, 0, h,
                Color.TRANSPARENT,
                ColorUtils.withAlpha(0xFF000000, themeId == Prefs.THEME_PURE_BLACK ? 255 : 185),
                Shader.TileMode.CLAMP
        ));
        rebuildGlowShaders(w, h);
    }

    private void rebuildGlowShaders(int w, int h) {
        if (w <= 0 || h <= 0) return;
        if (themeId == Prefs.THEME_PURE_BLACK) {
            glowPaint.setShader(null);
            glowPaint.setColor(Color.TRANSPARENT);
            secondaryGlowPaint.setShader(null);
            secondaryGlowPaint.setColor(Color.TRANSPARENT);
            return;
        }
        int alphaPrimary = themeId == Prefs.THEME_DYNAMIC ? 130 : 95;
        int alphaSecondary = themeId == Prefs.THEME_DYNAMIC ? 68 : 50;
        glowPaint.setShader(new RadialGradient(
                w * 0.28f, h * 0.16f, Math.max(w, h) * 0.62f,
                new int[]{
                        ColorUtils.withAlpha(currentGlow, alphaPrimary),
                        ColorUtils.withAlpha(currentGlow, alphaPrimary / 3),
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
        ));
        int coolTint = ColorUtils.blend(currentGlow, 0xFF1E293B, 0.45f);
        secondaryGlowPaint.setShader(new RadialGradient(
                w * 0.82f, h * 0.08f, Math.max(w, h) * 0.55f,
                new int[]{
                        ColorUtils.withAlpha(coolTint, alphaSecondary),
                        Color.TRANSPARENT
                },
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();

        boolean isPhotoTheme = (themeId == Prefs.THEME_CUSTOM_PHOTO || themeId == Prefs.THEME_SLIDESHOW);
        if (isPhotoTheme && wallpaperBitmap != null && !wallpaperBitmap.isRecycled()) {
            if (slideAlpha < 1f && prevWallpaperBitmap != null && !prevWallpaperBitmap.isRecycled()) {
                prevBitmapPaint.setAlpha(255);
                drawCenterCrop(canvas, prevWallpaperBitmap, w, h, prevBitmapPaint);
                bitmapPaint.setAlpha((int) (slideAlpha * 255));
                drawCenterCrop(canvas, wallpaperBitmap, w, h, bitmapPaint);
            } else {
                bitmapPaint.setAlpha(255);
                drawCenterCrop(canvas, wallpaperBitmap, w, h, bitmapPaint);
            }
            int dimAlpha;
            switch (wallpaperDim) {
                case Prefs.DIM_LIGHT:
                    dimAlpha = 64;
                    break;
                case Prefs.DIM_DARK:
                    dimAlpha = 174;
                    break;
                case Prefs.DIM_MEDIUM:
                default:
                    dimAlpha = 115;
                    break;
            }
            scrimPaint.setColor(Color.argb(dimAlpha, 6, 8, 14));
            canvas.drawRect(0, 0, w, h, scrimPaint);
            canvas.drawRect(0, 0, w, h, vignettePaint);
            return;
        }

        canvas.drawRect(0, 0, w, h, basePaint);
        if (themeId != Prefs.THEME_PURE_BLACK) {
            canvas.drawRect(0, 0, w, h, glowPaint);
            canvas.drawRect(0, 0, w, h, secondaryGlowPaint);
            canvas.drawRect(0, 0, w, h, vignettePaint);
        }
    }

    private void drawCenterCrop(Canvas canvas, Bitmap bmp, int viewW, int viewH, Paint paint) {
        int bw = bmp.getWidth();
        int bh = bmp.getHeight();
        if (bw <= 0 || bh <= 0 || viewW <= 0 || viewH <= 0) return;

        float scale = Math.max((float) viewW / bw, (float) viewH / bh);
        int cropW = Math.round(viewW / scale);
        int cropH = Math.round(viewH / scale);
        int left = Math.max(0, (bw - cropW) / 2);
        int top = Math.max(0, (bh - cropH) / 2);

        srcRect.set(left, top, Math.min(bw, left + cropW), Math.min(bh, top + cropH));
        dstRect.set(0f, 0f, viewW, viewH);
        canvas.drawBitmap(bmp, srcRect, dstRect, paint);
    }
}
