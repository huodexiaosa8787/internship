package com.ejia.office.ui.theme;

import android.graphics.Color;

public final class Colors {
    private Colors() {}

    public static final int Brand = Color.parseColor("#0B5B84");
    public static final int BrandDeep = Color.parseColor("#082B4A");
    public static final int BrandMid = Color.parseColor("#0D6C8F");
    public static final int BrandSoft = Color.parseColor("#E8F3F9");
    public static final int Teal = Color.parseColor("#0E9B95");
    public static final int TealSoft = Color.parseColor("#E4F5F3");
    public static final int Gold = Color.parseColor("#E8B86A");
    public static final int GoldDeep = Color.parseColor("#A9782D");
    public static final int GoldSoft = Color.parseColor("#FBF3E1");

    public static final int Ink = Color.parseColor("#152238");
    public static final int InkSecondary = Color.parseColor("#66758C");
    public static final int InkTertiary = Color.parseColor("#94A0B3");
    public static final int AppBg = Color.parseColor("#F5F7FB");
    public static final int CardWhite = Color.WHITE;
    public static final int Line = Color.parseColor("#E7ECF2");
    public static final int LineSoft = Color.parseColor("#F0F3F7");
    public static final int UpRed = Color.parseColor("#D64545");
    public static final int UpRedSoft = Color.parseColor("#FCEEEE");
    public static final int DownGreen = Color.parseColor("#1C9B69");

    public static final int PurpleSoft = Color.parseColor("#F0EDFB");
    public static final int Purple = Color.parseColor("#6E5CC5");
    public static final int BlueSoft = Color.parseColor("#E8F1FE");
    public static final int Blue = Color.parseColor("#2F6FED");
    public static final int OrangeSoft = Color.parseColor("#FDF0E4");
    public static final int Orange = Color.parseColor("#D47B2A");
    public static final int GreenSoft = Color.parseColor("#E6F6EE");
    public static final int Green = Color.parseColor("#21865B");

    public static int alpha(int color, float alpha) {
        return Color.argb((int) (alpha * 255 + 0.5f), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int blend(int color, int background, float alpha) {
        return Color.rgb(
                (int) (Color.red(color) * alpha + Color.red(background) * (1 - alpha)),
                (int) (Color.green(color) * alpha + Color.green(background) * (1 - alpha)),
                (int) (Color.blue(color) * alpha + Color.blue(background) * (1 - alpha))
        );
    }
}
