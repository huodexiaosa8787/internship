package com.ejia.office.ui.components;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import com.ejia.office.ui.theme.Colors;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

public final class Ui {
    private Ui() {}

    public static final int[] SoftPalette = {
            Colors.BlueSoft, Colors.TealSoft, Colors.OrangeSoft, Colors.PurpleSoft,
            Colors.UpRedSoft, Colors.GreenSoft, Colors.GoldSoft, 0xFFEAF2F8
    };
    public static final int[] StrongPalette = {
            Colors.Blue, Colors.Teal, Colors.Orange, Colors.Purple,
            Colors.UpRed, Colors.Green, 0xFFA9782D, 0xFF4B6B88
    };
    public static final int[] AvatarPalette = {
            0xFF2F6FED, 0xFF0E9B95, 0xFFD47B2A, 0xFF6E5CC5, 0xFFC05A5A, 0xFF21865B
    };

    public static int softColor(int index) { return SoftPalette[((index % SoftPalette.length) + SoftPalette.length) % SoftPalette.length]; }
    public static int strongColor(int index) { return StrongPalette[((index % StrongPalette.length) + StrongPalette.length) % StrongPalette.length]; }
    public static int avatarColor(int index) { return AvatarPalette[((index % AvatarPalette.length) + AvatarPalette.length) % AvatarPalette.length]; }

    public static String greetingForCurrentTime() {
        int hour = LocalTime.now().getHour();
        if (hour >= 5 && hour <= 10) return "上午好";
        if (hour >= 11 && hour <= 12) return "中午好";
        if (hour >= 13 && hour <= 17) return "下午好";
        return "晚上好";
    }

    public static int dp(Context c, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, c.getResources().getDisplayMetrics()));
    }

    public static float sp(Context c, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable roundRect(int fillColor, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable roundRect(int fillColor, float radiusPx, int strokeColor, int strokeWidthPx) {
        GradientDrawable d = roundRect(fillColor, radiusPx);
        d.setStroke(strokeWidthPx, strokeColor);
        return d;
    }

    public static GradientDrawable gradient(int[] colors, float radiusPx, GradientDrawable.Orientation orientation) {
        GradientDrawable d = new GradientDrawable(orientation, colors);
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable oval(int fillColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fillColor);
        return d;
    }

    public static GradientDrawable oval(int fillColor, int strokeColor, int strokeWidthPx) {
        GradientDrawable d = oval(fillColor);
        d.setStroke(strokeWidthPx, strokeColor);
        return d;
    }

    public static Drawable ripple(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x22000000), content, null);
    }

    public static void clickable(View v, Runnable onClick) {
        if (onClick == null) return;
        v.setClickable(true);
        v.setOnClickListener(view -> onClick.run());
        TypedValue tv = new TypedValue();
        v.getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        if (v.getForeground() == null && tv.resourceId != 0) {
            v.setForeground(ContextCompat.getDrawable(v.getContext(), tv.resourceId));
        }
    }

    public static void setRippleBackground(View v, Drawable content) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1F000000), content, null));
    }

    public static TextView text(Context c, String text, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTextColor(color);
        tv.setLineSpacing(0f, 1.0f);
        if (bold) tv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return tv;
    }

    public static TextView textMedium(Context c, String text, float sizeSp, int color) {
        TextView tv = text(c, text, sizeSp, color, false);
        tv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return tv;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams matchMatch() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    public static View space(Context c, int heightPx) {
        View v = new View(c);
        v.setLayoutParams(lp(1, heightPx));
        return v;
    }

    public static View hspace(Context c, int widthPx) {
        View v = new View(c);
        v.setLayoutParams(lp(widthPx, 1));
        return v;
    }

    public static ImageView icon(Context c, @DrawableRes int res, int tint, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(tint);
        int s = dp(c, sizeDp);
        iv.setLayoutParams(lp(s, s));
        return iv;
    }

    public static ImageView icon(Context c, @DrawableRes int res, int tint, float sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(tint);
        int s = Math.round(dp(c, 0) * 0f + sizeDp * c.getResources().getDisplayMetrics().density);
        iv.setLayoutParams(lp(s, s));
        return iv;
    }

    public static TextView pill(Context c, String text, int bg, int fg) {
        TextView tv = text(c, text, 10.5f, fg, false);
        tv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        tv.setMaxLines(1);
        tv.setPadding(dp(c, 7), dp(c, 3), dp(c, 7), dp(c, 3));
        tv.setBackground(roundRect(bg, dp(c, 7)));
        return tv;
    }

    public static LinearLayout card(Context c) {
        LinearLayout card = column(c);
        card.setBackground(roundRect(Colors.CardWhite, dp(c, 18), Colors.alpha(Colors.Line, 0.9f), dp(c, 1)));
        card.setClipToOutline(true);
        return card;
    }

    public static LinearLayout sectionHeader(Context c, String title, String action, Runnable onAction) {
        LinearLayout row = row(c);
        TextView t = text(c, title, 17f, Colors.Ink, true);
        row.addView(t, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null && onAction != null) {
            LinearLayout actionRow = row(c);
            TextView a = text(c, action, 12f, Colors.InkSecondary, false);
            actionRow.addView(a);
            actionRow.addView(hspace(c, dp(c, 2)));
            actionRow.addView(icon(c, com.ejia.office.R.drawable.ic_arrow_right, Colors.InkTertiary, 15));
            actionRow.setPadding(dp(c, 6), dp(c, 4), dp(c, 6), dp(c, 4));
            clickable(actionRow, onAction);
            row.addView(actionRow);
        }
        return row;
    }

    public static void addSectionTitle(LinearLayout parent, Context c, String title, String subtitle) {
        LinearLayout col = column(c);
        col.addView(text(c, title, 24f, Colors.Ink, true));
        col.addView(space(c, dp(c, 3)));
        col.addView(text(c, subtitle, 12f, Colors.InkSecondary, false));
        parent.addView(col);
    }
}
