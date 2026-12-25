package com.mytvlauncher.home;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class TextInputDialog {
    public interface Callback {
        void onSubmit(String text);
    }

    private TextInputDialog() {}

    public static void show(Context context, String title, String hint, String initial, Callback callback) {
        final Dialog dialog = new Dialog(context, R.style.FrostedDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(context, 26), dp(context, 22), dp(context, 26), dp(context, 22));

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
        titleView.setPadding(0, 0, 0, dp(context, 12));
        root.addView(titleView);

        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setHintTextColor(0x66FFFFFF);
        input.setTextColor(Color.WHITE);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (initial != null) {
            input.setText(initial);
            input.setSelection(initial.length());
        }
        input.setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12));
        GradientDrawable fieldBg = new GradientDrawable();
        fieldBg.setColor(0x20FFFFFF);
        fieldBg.setCornerRadius(dp(context, 12));
        fieldBg.setStroke(dp(context, 1), 0x44FFFFFF);
        input.setBackground(fieldBg);
        root.addView(input);

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        brlp.topMargin = dp(context, 16);
        btnRow.setLayoutParams(brlp);

        TextView cancel = makeButton(context, "Cancel", false);
        cancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        clp.rightMargin = dp(context, 10);
        btnRow.addView(cancel, clp);

        TextView save = makeButton(context, "Save", true);
        save.setOnClickListener(v -> {
            String value = input.getText().toString().trim();
            dialog.dismiss();
            if (callback != null) callback.onSubmit(value);
        });
        btnRow.addView(save);
        root.addView(btnRow);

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
        input.requestFocus();
    }

    private static TextView makeButton(Context ctx, String label, boolean primary) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(primary ? 0xFF0E131D : 0xEEFFFFFF);
        tv.setPadding(dp(ctx, 20), dp(ctx, 10), dp(ctx, 20), dp(ctx, 10));
        tv.setFocusable(true);
        tv.setClickable(true);

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(primary ? 0xDDF5F7FA : 0x1FFFFFFF);
        normal.setCornerRadius(dp(ctx, 12));

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0xFFFFFFFF);
        focused.setCornerRadius(dp(ctx, 12));

        tv.setBackground(normal);
        tv.setOnFocusChangeListener((v, hasFocus) -> {
            v.setBackground(hasFocus ? focused : normal);
            tv.setTextColor(hasFocus ? 0xFF0E131D : (primary ? 0xFF0E131D : 0xEEFFFFFF));
            v.animate().scaleX(hasFocus ? 1.05f : 1f).scaleY(hasFocus ? 1.05f : 1f).setDuration(110).start();
        });
        return tv;
    }

    private static int dp(Context ctx, float v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()
        );
    }
}
