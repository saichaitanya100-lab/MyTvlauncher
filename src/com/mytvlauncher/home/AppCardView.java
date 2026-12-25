package com.mytvlauncher.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class AppCardView extends LinearLayout {
    public interface Listener {
        void onFocusGained(AppCardView card, AppEntry entry);
        void onClick(AppEntry entry);
        void onLongClick(AppEntry entry);
    }

    private final AppEntry entry;
    private final FrameLayout wrapper;
    private final View auraView;
    private final FrameLayout tile;
    private final View sheenOverlay;
    private final View glintSweep;
    private final View focusBorder;
    private final TextView labelView;
    private final int cardWidthPx;
    private final int labelMode;
    private final boolean isDock;
    private final boolean brandGlow;
    private final boolean parallax;
    private final OvershootInterpolator focusInterp = new OvershootInterpolator(1.32f);
    private ValueAnimator tiltAnimator;

    public AppCardView(
            Context context,
            AppEntry entry,
            int cardWidthPx,
            int cardHeightPx,
            int cornerRadiusPx,
            int labelMode,
            int cardStyle,
            boolean brandGlow,
            boolean parallax,
            boolean isDock,
            Listener listener) {
        super(context);
        this.entry = entry;
        this.cardWidthPx = cardWidthPx;
        this.labelMode = labelMode;
        this.brandGlow = brandGlow;
        this.parallax = parallax;
        this.isDock = isDock;

        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setClipChildren(false);
        setClipToPadding(false);
        setFocusable(true);
        setFocusableInTouchMode(false);
        setClickable(true);
        setLongClickable(true);

        wrapper = new FrameLayout(context);
        wrapper.setLayoutParams(new LayoutParams(cardWidthPx, cardHeightPx));
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);

        // Brand-colored soft outer glow aura (appears behind focused tile)
        auraView = new View(context);
        int auraPad = dp(10);
        FrameLayout.LayoutParams auraLp = new FrameLayout.LayoutParams(
                cardWidthPx + auraPad * 2,
                cardHeightPx + auraPad * 2,
                Gravity.CENTER
        );
        auraView.setLayoutParams(auraLp);
        GradientDrawable aura = new GradientDrawable();
        aura.setCornerRadius(cornerRadiusPx + dp(8));
        aura.setColor(ColorUtils.withAlpha(entry.accentColor, 140));
        auraView.setBackground(aura);
        auraView.setAlpha(0f);
        wrapper.addView(auraView);

        tile = new FrameLayout(context);
        tile.setLayoutParams(new FrameLayout.LayoutParams(cardWidthPx, cardHeightPx, Gravity.CENTER));
        tile.setCameraDistance(getResources().getDisplayMetrics().density * 4800f);
        tile.setClipToOutline(true);
        tile.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });
        tile.setElevation(dp(4));

        boolean darkGlassMode = (cardStyle == Prefs.CARD_DARK_GLASS) && entry.type == AppEntry.TYPE_APP;
        if (darkGlassMode) {
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{
                            ColorUtils.blend(0xFF1A2232, entry.accentColor, 0.28f),
                            ColorUtils.blend(0xFF0E131D, entry.accentColor, 0.12f)
                    }
            );
            bg.setCornerRadius(cornerRadiusPx);
            bg.setStroke(dp(1), 0x26FFFFFF);
            tile.setBackground(bg);
        } else {
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{
                            ColorUtils.blend(entry.accentColor, 0xFF1F2937, 0.35f),
                            ColorUtils.darken(entry.accentColor, 0.42f)
                    }
            );
            bg.setCornerRadius(cornerRadiusPx);
            tile.setBackground(bg);
        }

        if (!darkGlassMode && entry.banner != null) {
            ImageView bannerImg = new ImageView(context);
            bannerImg.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
            ));
            bannerImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bannerImg.setImageDrawable(entry.banner);
            tile.addView(bannerImg);
        } else if (entry.type == AppEntry.TYPE_INPUT || entry.type == AppEntry.TYPE_SYSTEM) {
            LinearLayout inner = new LinearLayout(context);
            inner.setOrientation(VERTICAL);
            inner.setGravity(Gravity.CENTER);
            inner.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
            ));
            ImageView ic = new ImageView(context);
            int icSize = (int) (cardHeightPx * 0.40f);
            ic.setLayoutParams(new LayoutParams(icSize, icSize));
            if (entry.iconRes != 0) {
                ic.setImageResource(entry.iconRes);
                ic.setColorFilter(Color.WHITE);
            }
            inner.addView(ic);
            TextView badge = new TextView(context);
            badge.setText(entry.label);
            badge.setGravity(Gravity.CENTER);
            badge.setLayoutParams(new LayoutParams(
                    LayoutParams.WRAP_CONTENT,
                    LayoutParams.WRAP_CONTENT
            ));
            badge.setTextColor(0xEEFFFFFF);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            badge.setPadding(dp(8), dp(4), dp(8), 0);
            badge.setSingleLine(true);
            badge.setEllipsize(TextUtils.TruncateAt.END);
            inner.addView(badge);
            tile.addView(inner);
        } else {
            // Dark Glass card OR app without TV banner
            LinearLayout inner = new LinearLayout(context);
            inner.setOrientation(VERTICAL);
            inner.setGravity(Gravity.CENTER);
            inner.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
            ));
            if (entry.icon != null) {
                ImageView iconImg = new ImageView(context);
                int icSize = (int) (cardHeightPx * (darkGlassMode ? 0.46f : 0.62f));
                iconImg.setLayoutParams(new LayoutParams(icSize, icSize));
                iconImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconImg.setImageDrawable(entry.icon);
                inner.addView(iconImg);
            }
            if (darkGlassMode) {
                TextView title = new TextView(context);
                title.setText(entry.label);
                title.setGravity(Gravity.CENTER);
                title.setLayoutParams(new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
                title.setTextColor(0xE8FFFFFF);
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                title.setPadding(dp(8), dp(4), dp(8), 0);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                inner.addView(title);
            }
            tile.addView(inner);
        }

        // Top gloss sheen overlay
        sheenOverlay = new View(context);
        sheenOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x42FFFFFF, 0x0EFFFFFF, 0x00FFFFFF}
        );
        sheen.setCornerRadius(cornerRadiusPx);
        sheenOverlay.setBackground(sheen);
        sheenOverlay.setAlpha(0f);
        tile.addView(sheenOverlay);

        // Animated diagonal glint sweep (signature Apple TV shine!)
        glintSweep = new View(context);
        int glintW = (int) (cardWidthPx * 0.55f);
        glintSweep.setLayoutParams(new FrameLayout.LayoutParams(glintW, cardHeightPx * 2, Gravity.CENTER));
        GradientDrawable glint = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00FFFFFF, 0x3AFFFFFF, 0x00FFFFFF}
        );
        glintSweep.setBackground(glint);
        glintSweep.setRotation(22f);
        glintSweep.setTranslationX(-cardWidthPx);
        glintSweep.setAlpha(0f);
        tile.addView(glintSweep);

        // Specular translucent border rim
        focusBorder = new View(context);
        focusBorder.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        GradientDrawable border = new GradientDrawable();
        border.setColor(Color.TRANSPARENT);
        border.setCornerRadius(cornerRadiusPx);
        border.setStroke(dp(2), 0xE8FFFFFF);
        focusBorder.setBackground(border);
        focusBorder.setAlpha(0f);
        tile.addView(focusBorder);

        wrapper.addView(tile);
        addView(wrapper);

        // Label below card
        labelView = new TextView(context);
        LayoutParams labelLp = new LayoutParams(cardWidthPx, LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(6);
        labelView.setLayoutParams(labelLp);
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setText(entry.label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        labelView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelView.setTextColor(0xF2FFFFFF);
        labelView.setShadowLayer(4f, 0f, 1.5f, 0xAA000000);

        if (labelMode == Prefs.LABEL_NEVER || (isDock && labelMode != Prefs.LABEL_ALWAYS)) {
            labelView.setVisibility(GONE);
            labelView.setAlpha(0f);
        } else if (labelMode == Prefs.LABEL_FOCUSED) {
            labelView.setAlpha(0f);
        } else {
            labelView.setAlpha(0.78f);
        }
        addView(labelView);

        setOnFocusChangeListener((v, hasFocus) -> {
            animateFocus(hasFocus);
            if (hasFocus && listener != null) {
                listener.onFocusGained(AppCardView.this, entry);
            }
        });

        setOnClickListener(v -> {
            if (listener != null) listener.onClick(entry);
        });

        setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onLongClick(entry);
                return true;
            }
            return false;
        });
    }

    public AppEntry getEntry() {
        return entry;
    }

    private void animateFocus(boolean focused) {
        if (tiltAnimator != null) tiltAnimator.cancel();

        float scale = focused ? (isDock ? 1.10f : 1.09f) : 1.0f;
        float elev = focused ? dp(20) : dp(4);
        tile.animate()
                .scaleX(scale)
                .scaleY(scale)
                .translationZ(elev)
                .setDuration(focused ? 220 : 160)
                .setInterpolator(focusInterp)
                .start();

        if (brandGlow) {
            auraView.animate()
                    .alpha(focused ? 0.55f : 0f)
                    .scaleX(focused ? 1.06f : 0.94f)
                    .scaleY(focused ? 1.06f : 0.94f)
                    .setDuration(focused ? 240 : 160)
                    .start();
        }

        sheenOverlay.animate()
                .alpha(focused ? 1f : 0f)
                .setDuration(180)
                .start();

        focusBorder.animate()
                .alpha(focused ? 1f : 0f)
                .setDuration(160)
                .start();

        if (focused && parallax) {
            // Subtle 3D tilt-in and settle + light glint sweep
            tiltAnimator = ValueAnimator.ofFloat(0f, 1f);
            tiltAnimator.setDuration(420);
            tiltAnimator.setInterpolator(new DecelerateInterpolator(1.6f));
            tiltAnimator.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                float wave = (float) Math.sin(t * Math.PI);
                tile.setRotationY(wave * 5.2f);
                tile.setRotationX(-wave * 3.2f);
            });
            tiltAnimator.start();

            glintSweep.setTranslationX(-cardWidthPx);
            glintSweep.setAlpha(0.85f);
            glintSweep.animate()
                    .translationX(cardWidthPx)
                    .alpha(0f)
                    .setDuration(480)
                    .setInterpolator(new DecelerateInterpolator(1.3f))
                    .start();
        } else {
            tile.setRotationX(0f);
            tile.setRotationY(0f);
            glintSweep.setAlpha(0f);
        }

        if (labelMode == Prefs.LABEL_FOCUSED && !isDock) {
            labelView.setVisibility(VISIBLE);
            labelView.animate()
                    .alpha(focused ? 1f : 0f)
                    .translationY(focused ? dp(4) : 0f)
                    .setDuration(180)
                    .start();
        } else if (labelMode == Prefs.LABEL_ALWAYS) {
            labelView.animate()
                    .alpha(focused ? 1f : 0.72f)
                    .translationY(focused ? dp(4) : 0f)
                    .setDuration(180)
                    .start();
        }
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()
        );
    }
}
