package com.mytvlauncher.home;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

public final class AppEntry {
    public static final int TYPE_APP = 0;
    public static final int TYPE_INPUT = 1;
    public static final int TYPE_SYSTEM = 2;

    public final int type;
    public final String label;
    public final String subtitle;
    public final String packageName;
    public final ComponentName componentName;
    public final String inputId;
    public final Drawable banner;
    public final Drawable icon;
    public final int accentColor;
    public final int iconRes;
    public boolean isPinned;
    public boolean isHidden;

    public AppEntry(
            int type,
            String label,
            String subtitle,
            String packageName,
            ComponentName componentName,
            String inputId,
            Drawable banner,
            Drawable icon,
            int accentColor,
            int iconRes) {
        this.type = type;
        this.label = label;
        this.subtitle = subtitle;
        this.packageName = packageName;
        this.componentName = componentName;
        this.inputId = inputId;
        this.banner = banner;
        this.icon = icon;
        this.accentColor = accentColor;
        this.iconRes = iconRes;
    }

    public String getKey() {
        if (type == TYPE_INPUT && inputId != null) return "input:" + inputId;
        return packageName != null ? packageName : label;
    }
}
