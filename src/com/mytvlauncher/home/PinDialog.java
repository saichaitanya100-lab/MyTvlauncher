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
import android.widget.TextView;

public final class PinDialog {
    public interface Callback {
        void onPinEntered(String pin);
    }

    private PinDialog() {}

    public static void show(Context context, String title, String subtitle, Callback callback) {
        final Dialog dialog = new Dialog(context, R.style.FrostedDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final StringBuilder entered = new StringBuilder();

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(context, 28), dp(context, 24), dp(context, 28), dp(context, 24));

        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xEC1B2230, 0xF510151F}
        );
        panelBg.setCornerRadius(dp(context, 24));
        panelBg.setStroke(dp(context, 1), 0x38FFFFFF);
        root.setBackground(panelBg);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(titleView);

        TextView subView = new TextView(context);
        subView.setText(subtitle);
        subView.setTextColor(0x99FFFFFF);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        subView.setPadding(0, dp(context, 4), 0, dp(context, 14));
        root.addView(subView);

        TextView dotsView = new TextView(context);
        dotsView.setText("\u25CB   \u25CB   \u25CB   \u25CB");
        dotsView.setTextColor(Color.WHITE);
        dotsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f);
        dotsView.setPadding(0, 0, 0, dp(context, 18));
        root.addView(dotsView);

        Runnable refreshDots = () -> {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                if (i > 0) sb.append("   ");
                sb.append(i < entered.length() ? "\u25CF" : "\u25CB");
            }
            dotsView.setText(sb.toString());
        };

        String[][] rows = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {"C", "0", "\u232B"}
        };

        View firstBtn = null;
        for (String[] rowKeys : rows) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rlp.bottomMargin = dp(context, 8);
            row.setLayoutParams(rlp);

            for (String key : rowKeys) {
                TextView btn = new TextView(context);
                btn.setText(key);
                btn.setGravity(Gravity.CENTER);
                btn.setTextColor(Color.WHITE);
                btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
                btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                btn.setFocusable(true);
                btn.setClickable(true);

                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(context, 72), dp(context, 48));
                blp.leftMargin = dp(context, 5);
                blp.rightMargin = dp(context, 5);
                btn.setLayoutParams(blp);

                GradientDrawable normal = new GradientDrawable();
                normal.setColor(0x1CFFFFFF);
                normal.setCornerRadius(dp(context, 14));
                GradientDrawable focused = new GradientDrawable();
                focused.setColor(0xF5FFFFFF);
                focused.setCornerRadius(dp(context, 14));
                btn.setBackground(normal);

                btn.setOnFocusChangeListener((v, hasFocus) -> {
                    v.setBackground(hasFocus ? focused : normal);
                    btn.setTextColor(hasFocus ? 0xFF0E131D : Color.WHITE);
                    v.animate().scaleX(hasFocus ? 1.07f : 1f).scaleY(hasFocus ? 1.07f : 1f).setDuration(110).start();
                });

                btn.setOnClickListener(v -> {
                    if ("C".equals(key)) {
                        entered.setLength(0);
                        refreshDots.run();
                    } else if ("\u232B".equals(key)) {
                        if (entered.length() > 0) {
                            entered.deleteCharAt(entered.length() - 1);
                            refreshDots.run();
                        }
                    } else if (entered.length() < 4) {
                        entered.append(key);
                        refreshDots.run();
                        if (entered.length() == 4) {
                            String pin = entered.toString();
                            dialog.dismiss();
                            if (callback != null) callback.onPinEntered(pin);
                        }
                    }
                });

                row.addView(btn);
                if (firstBtn == null) firstBtn = btn;
            }
            root.addView(row);
        }

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = dp(context, 330);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            w.setAttributes(lp);
        }
        dialog.show();
        if (firstBtn != null) firstBtn.requestFocus();
    }

    private static int dp(Context ctx, float v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()
        );
    }
}
