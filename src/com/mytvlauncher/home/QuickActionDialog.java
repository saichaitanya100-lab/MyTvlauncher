package com.mytvlauncher.home;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

public final class QuickActionDialog {
    public static final class Item {
        public final String title;
        public final String value;
        public final Runnable action;
        public final boolean destructive;

        public Item(String title, String value, Runnable action) {
            this(title, value, action, false);
        }

        public Item(String title, String value, Runnable action, boolean destructive) {
            this.title = title;
            this.value = value;
            this.action = action;
            this.destructive = destructive;
        }
    }

    private QuickActionDialog() {}

    public static void show(Context context, String title, String subtitle, List<Item> items) {
        final Dialog dialog = new Dialog(context, R.style.FrostedDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int padH = dp(context, 26);
        int padV = dp(context, 22);
        root.setPadding(padH, padV, padH, padV);

        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xEC1B2230, 0xF210151F}
        );
        panelBg.setCornerRadius(dp(context, 24));
        panelBg.setStroke(dp(context, 1), 0x38FFFFFF);
        root.setBackground(panelBg);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subView = new TextView(context);
            subView.setText(subtitle);
            subView.setTextColor(0x99FFFFFF);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            subView.setPadding(0, dp(context, 3), 0, dp(context, 14));
            root.addView(subView);
        } else {
            View spacer = new View(context);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(1, dp(context, 12)));
            root.addView(spacer);
        }

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        root.addView(scroll, scrollLp);

        View firstFocus = null;
        for (Item item : items) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setFocusable(true);
            row.setClickable(true);
            int rowPadH = dp(context, 16);
            int rowPadV = dp(context, 12);
            row.setPadding(rowPadH, rowPadV, rowPadH, rowPadV);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rlp.bottomMargin = dp(context, 6);
            row.setLayoutParams(rlp);

            final GradientDrawable normalBg = new GradientDrawable();
            normalBg.setColor(0x14FFFFFF);
            normalBg.setCornerRadius(dp(context, 14));

            final GradientDrawable focusedBg = new GradientDrawable();
            focusedBg.setColor(item.destructive ? 0xFFE5484D : 0xF5FFFFFF);
            focusedBg.setCornerRadius(dp(context, 14));

            row.setBackground(normalBg);

            TextView nameView = new TextView(context);
            nameView.setText(item.title);
            nameView.setTextColor(item.destructive ? 0xFFFF8F92 : 0xEEFFFFFF);
            nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            nameView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(nameView, nlp);

            TextView valView = null;
            if (item.value != null && !item.value.isEmpty()) {
                valView = new TextView(context);
                valView.setText(item.value);
                valView.setTextColor(0xAAFFFFFF);
                valView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                row.addView(valView);
            }

            final TextView finalValView = valView;
            row.setOnFocusChangeListener((v, hasFocus) -> {
                v.setBackground(hasFocus ? focusedBg : normalBg);
                int textColor = hasFocus
                        ? (item.destructive ? Color.WHITE : 0xFF0E131D)
                        : (item.destructive ? 0xFFFF8F92 : 0xEEFFFFFF);
                nameView.setTextColor(textColor);
                if (finalValView != null) {
                    finalValView.setTextColor(hasFocus ? 0xCC0E131D : 0xAAFFFFFF);
                }
                v.animate().scaleX(hasFocus ? 1.02f : 1f).scaleY(hasFocus ? 1.02f : 1f).setDuration(120).start();
            });

            row.setOnClickListener(v -> {
                dialog.dismiss();
                if (item.action != null) {
                    item.action.run();
                }
            });

            list.addView(row);
            if (firstFocus == null) firstFocus = row;
        }

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = dp(context, 420);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            w.setAttributes(lp);
        }
        dialog.show();
        if (firstFocus != null) {
            firstFocus.requestFocus();
        }
    }

    private static int dp(Context ctx, float v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()
        );
    }
}
