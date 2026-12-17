package com.ejia.office.ui.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;

import com.ejia.office.R;
import com.ejia.office.data.MockData;
import com.ejia.office.data.Models;
import com.ejia.office.ui.components.OnMessage;
import com.ejia.office.ui.components.Ui;
import com.ejia.office.ui.theme.Colors;
import com.google.android.material.bottomsheet.BottomSheetDialog;

public class HomeScreen {
    private final Context c;
    private OnMessage onMessage;

    public HomeScreen(Context context) {
        this.c = context;
    }

    public View build(Runnable onOpenAi, Runnable onOpenNativeAi, OnMessage onMessage) {
        this.onMessage = onMessage;
        LinearLayout root = Ui.column(c);
        root.setBackgroundColor(0xFFF2F6FC);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 背景板：柔和渐变 + 装饰光斑 + 圆环，营造层次
        FrameLayout stage = new FrameLayout(c);
        GradientDrawable pageBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFDCEBFC, 0xFFEDF4FD, 0xFFF4F8FD, 0xFFF6F9FE});
        stage.setBackground(pageBg);
        root.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 左上角淡蓝光晕
        View glowTop = new View(c);
        GradientDrawable glowTopBg = new GradientDrawable();
        glowTopBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowTopBg.setGradientRadius(Ui.dp(c, 170));
        glowTopBg.setColors(new int[]{0x8066B4F5, 0x3366B4F5, 0x0066B4F5});
        glowTop.setBackground(glowTopBg);
        FrameLayout.LayoutParams glowTopLp = new FrameLayout.LayoutParams(
                Ui.dp(c, 340), Ui.dp(c, 340), Gravity.TOP | Gravity.START);
        glowTopLp.topMargin = Ui.dp(c, -120);
        glowTopLp.leftMargin = Ui.dp(c, -140);
        stage.addView(glowTop, glowTopLp);

        // 右侧中部淡紫光晕
        View glowMid = new View(c);
        GradientDrawable glowMidBg = new GradientDrawable();
        glowMidBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowMidBg.setGradientRadius(Ui.dp(c, 140));
        glowMidBg.setColors(new int[]{0x667D8CF0, 0x267D8CF0, 0x007D8CF0});
        glowMid.setBackground(glowMidBg);
        FrameLayout.LayoutParams glowMidLp = new FrameLayout.LayoutParams(
                Ui.dp(c, 280), Ui.dp(c, 280), Gravity.TOP | Gravity.END);
        glowMidLp.topMargin = Ui.dp(c, 250);
        glowMidLp.rightMargin = Ui.dp(c, -130);
        stage.addView(glowMid, glowMidLp);

        // 底部淡青装饰圆
        View glowBottom = new View(c);
        GradientDrawable glowBottomBg = new GradientDrawable();
        glowBottomBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowBottomBg.setGradientRadius(Ui.dp(c, 150));
        glowBottomBg.setColors(new int[]{0x5546C6D8, 0x1F46C6D8, 0x0046C6D8});
        glowBottom.setBackground(glowBottomBg);
        FrameLayout.LayoutParams glowBottomLp = new FrameLayout.LayoutParams(
                Ui.dp(c, 300), Ui.dp(c, 300), Gravity.BOTTOM | Gravity.START);
        glowBottomLp.bottomMargin = Ui.dp(c, -140);
        glowBottomLp.leftMargin = Ui.dp(c, -120);
        stage.addView(glowBottom, glowBottomLp);

        // 顶部装饰圆环
        View ring = new View(c);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(0x00000000);
        ringBg.setStroke(Ui.dp(c, 1), 0x3366A9EA);
        ring.setBackground(ringBg);
        FrameLayout.LayoutParams ringLp = new FrameLayout.LayoutParams(
                Ui.dp(c, 150), Ui.dp(c, 150), Gravity.TOP | Gravity.END);
        ringLp.topMargin = Ui.dp(c, 70);
        ringLp.rightMargin = Ui.dp(c, -40);
        stage.addView(ring, ringLp);

        View ring2 = new View(c);
        GradientDrawable ring2Bg = new GradientDrawable();
        ring2Bg.setShape(GradientDrawable.OVAL);
        ring2Bg.setColor(0x00000000);
        ring2Bg.setStroke(Ui.dp(c, 1), 0x267D8CF0);
        ring2.setBackground(ring2Bg);
        FrameLayout.LayoutParams ring2Lp = new FrameLayout.LayoutParams(
                Ui.dp(c, 90), Ui.dp(c, 90), Gravity.TOP | Gravity.END);
        ring2Lp.topMargin = Ui.dp(c, 100);
        ring2Lp.rightMargin = Ui.dp(c, 16);
        stage.addView(ring2, ring2Lp);

        LinearLayout pageCol = Ui.column(c);
        stage.addView(pageCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        pageCol.addView(buildHeader(onOpenAi, onOpenNativeAi));

        androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(c);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(0x00000000);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = Ui.column(c);
        content.setPadding(Ui.dp(c, 18), Ui.dp(c, 2), Ui.dp(c, 18), Ui.dp(c, 20));

        content.addView(buildBanner());
        content.addView(Ui.space(c, Ui.dp(c, 12)));
        content.addView(buildQuickEntries());
        content.addView(Ui.space(c, Ui.dp(c, 12)));
        content.addView(buildMarket());
        content.addView(Ui.space(c, Ui.dp(c, 14)));
        content.addView(buildNews());
        content.addView(Ui.space(c, Ui.dp(c, 16)));

        TextView footer = Ui.text(c, "员工 · 让工作更简单", 7.7f, Colors.InkTertiary, false);
        footer.setGravity(Gravity.CENTER);
        content.addView(footer, Ui.matchWrap());

        scroll.addView(content);
        pageCol.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private View buildHeader(Runnable onOpenAi, Runnable onOpenNativeAi) {
        LinearLayout header = Ui.row(c);
        header.setPadding(Ui.dp(c, 18), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        header.setBackgroundColor(0x00FFFFFF);

        // Brand mark
        FrameLayout mark = new FrameLayout(c);
        GradientDrawable markBg = Ui.gradient(new int[]{0xFF0A3F66, Colors.BrandMid}, Ui.dp(c, 11),
                GradientDrawable.Orientation.TL_BR);
        mark.setBackground(markBg);
        TextView e = Ui.text(c, "员", 15.5f, 0xFFFFFFFF, true);
        FrameLayout.LayoutParams eLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        mark.addView(e, eLp);
        View dot = new View(c);
        dot.setBackground(Ui.oval(Colors.Gold));
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(Ui.dp(c, 6), Ui.dp(c, 6), Gravity.TOP | Gravity.END);
        dotLp.topMargin = Ui.dp(c, 6);
        dotLp.rightMargin = Ui.dp(c, 6);
        mark.addView(dot, dotLp);
        header.addView(mark, Ui.lp(Ui.dp(c, 36), Ui.dp(c, 36)));

        header.addView(Ui.hspace(c, Ui.dp(c, 10)));

        LinearLayout titleCol = Ui.column(c);
        LinearLayout titleRow = Ui.row(c);
        titleRow.addView(Ui.text(c, "员工", 13.2f, Colors.Ink, true));
        titleRow.addView(Ui.hspace(c, Ui.dp(c, 6)));
        TextView ver = Ui.pill(c, "企业版", Colors.BrandSoft, Colors.Brand);
        ver.setTextSize(7.4f);
        titleRow.addView(ver);
        titleCol.addView(titleRow);
        titleCol.addView(Ui.space(c, Ui.dp(c, 1)));
        TextView greeting = Ui.text(c,
                Ui.greetingForCurrentTime() + "，彭俊辉 · 今天也要元气满满", 8.1f, Colors.InkSecondary, false);
        greeting.setSingleLine(true);
        greeting.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleCol.addView(greeting);
        header.addView(titleCol, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        header.addView(Ui.hspace(c, Ui.dp(c, 8)));
        header.addView(buildAiButton(onOpenAi, false));
        header.addView(Ui.hspace(c, Ui.dp(c, 8)));
        header.addView(buildAiButton(onOpenNativeAi, true));
        return header;
    }

    private View buildAiButton(Runnable onClick, boolean nativeStyle) {
        FrameLayout btn = new FrameLayout(c);
        GradientDrawable bg = Ui.gradient(new int[]{0xFFEDF9FD, 0xFFF9FCFF}, Ui.dp(c, 18),
                GradientDrawable.Orientation.TL_BR);
        bg.setStroke(Ui.dp(c, 1), Colors.alpha(Colors.Brand, 0.16f));
        btn.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x220B5B84), bg, null));
        btn.setContentDescription(nativeStyle ? "打开原生智能问答" : "打开智能问答");
        int s = Ui.dp(c, 36);
        btn.setLayoutParams(Ui.lp(s, s));
        ImageView icon = new ImageView(c);
        if (nativeStyle) {
            GradientDrawable nativeBg = Ui.gradient(new int[]{0xFF0D6B96, Colors.Brand}, Ui.dp(c, 18),
                    GradientDrawable.Orientation.TL_BR);
            btn.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x33082B4A), nativeBg, null));
            icon.setImageResource(R.drawable.ic_headset);
            icon.setColorFilter(0xFFFFFFFF);
        } else {
            icon.setImageResource(R.drawable.ic_auto_awesome);
            icon.setColorFilter(Colors.Brand);
        }
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(Ui.dp(c, 19), Ui.dp(c, 19), Gravity.CENTER);
        btn.addView(icon, iconLp);
        View dot = new View(c);
        dot.setBackground(Ui.oval(Colors.UpRed));
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(Ui.dp(c, 5), Ui.dp(c, 5), Gravity.TOP | Gravity.END);
        dotLp.topMargin = Ui.dp(c, 7);
        dotLp.rightMargin = Ui.dp(c, 7);
        btn.addView(dot, dotLp);
        btn.setClickable(true);
        btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    private View buildBanner() {
        FrameLayout banner = new FrameLayout(c);
        float radius = Ui.dp(c, 22);
        ImageView img = new ImageView(c);
        img.setImageResource(R.drawable.banner_home);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        banner.addView(img, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View hGrad = new View(c);
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Colors.alpha(0xFF2F7FD6, 0.55f), Colors.alpha(0xFF2F7FD6, 0.22f), 0x00FFFFFF});
        hGrad.setBackground(hg);
        banner.addView(hGrad, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View vGrad = new View(c);
        GradientDrawable vg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, Colors.alpha(0xFF1F6FC4, 0.30f)});
        vGrad.setBackground(vg);
        banner.addView(vGrad, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // top tag
        LinearLayout tag = Ui.row(c);
        tag.setBackground(Ui.roundRect(Colors.alpha(0xFFFFFFFF, 0.13f), Ui.dp(c, 8)));
        tag.setPadding(Ui.dp(c, 9), Ui.dp(c, 5), Ui.dp(c, 9), Ui.dp(c, 5));
        View tagDot = new View(c);
        tagDot.setBackground(Ui.oval(Colors.Gold));
        tag.addView(tagDot, Ui.lp(Ui.dp(c, 5), Ui.dp(c, 5)));
        tag.addView(Ui.hspace(c, Ui.dp(c, 6)));
        tag.addView(Ui.text(c, "3.0 · 智慧办公", 7.4f, Colors.alpha(0xFFFFFFFF, 0.92f), false));
        FrameLayout.LayoutParams tagLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        tagLp.leftMargin = Ui.dp(c, 16);
        tagLp.topMargin = Ui.dp(c, 13);
        banner.addView(tag, tagLp);

        // bottom text block
        LinearLayout bottom = Ui.column(c);
        TextView title = Ui.text(c, "让协作更简单\n让工作更高效", 14.7f, 0xFFFFFFFF, true);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 14.7f);
        title.setLineSpacing(Ui.dp(c, 2), 1f);
        bottom.addView(title);
        bottom.addView(Ui.space(c, Ui.dp(c, 5)));
        LinearLayout subRow = Ui.row(c);
        TextView subTitle = Ui.text(c, "探索智慧办公新体验", 7.7f, Colors.alpha(0xFFFFFFFF, 0.72f), false);
        subTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 7.7f);
        subRow.addView(subTitle);
        subRow.addView(Ui.hspace(c, Ui.dp(c, 7)));
        subRow.addView(Ui.icon(c, R.drawable.ic_arrow_outward, Colors.alpha(0xFFFFFFFF, 0.9f), 14));
        bottom.addView(subRow);
        FrameLayout.LayoutParams bottomLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        bottomLp.leftMargin = Ui.dp(c, 16);
        bottomLp.rightMargin = Ui.dp(c, 56);
        bottomLp.bottomMargin = Ui.dp(c, 13);
        banner.addView(bottom, bottomLp);

        // bottom-right arrow circle
        FrameLayout arrow = new FrameLayout(c);
        arrow.setBackground(Ui.oval(Colors.alpha(0xFFFFFFFF, 0.16f)));
        ImageView arrowIcon = new ImageView(c);
        arrowIcon.setImageResource(R.drawable.ic_arrow_outward);
        arrowIcon.setColorFilter(0xFFFFFFFF);
        arrow.addView(arrowIcon, new FrameLayout.LayoutParams(Ui.dp(c, 17), Ui.dp(c, 17), Gravity.CENTER));
        FrameLayout.LayoutParams arrowLp = new FrameLayout.LayoutParams(Ui.dp(c, 30), Ui.dp(c, 30), Gravity.BOTTOM | Gravity.END);
        arrowLp.rightMargin = Ui.dp(c, 14);
        arrowLp.bottomMargin = Ui.dp(c, 14);
        banner.addView(arrow, arrowLp);

        int screenWidth = c.getResources().getDisplayMetrics().widthPixels;
        int width = screenWidth - Ui.dp(c, 36);
        int height = Math.min(Math.round(width / 2.55f), Ui.dp(c, 152));

        FrameLayout wrapper = new FrameLayout(c);
        wrapper.setBackground(Ui.roundRect(0xFF2E86DE, radius));
        wrapper.setClipToOutline(true);
        wrapper.setClickable(true);
        wrapper.setOnClickListener(v -> onMessage.show("3.0 智慧办公体验已开启，更多功能敬请期待"));
        wrapper.addView(banner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        wrapper.setLayoutParams(new LinearLayout.LayoutParams(width, height));
        return wrapper;
    }

    // ===================== 富样式组件 =====================
    private View sectionTitle(String title, String subtitle, String action, Runnable onAction) {
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View accent = new View(c);
        GradientDrawable accentBg = Ui.gradient(new int[]{0xFF4AA3F5, 0xFF1565C9}, Ui.dp(c, 2),
                GradientDrawable.Orientation.TOP_BOTTOM);
        accent.setBackground(accentBg);
        row.addView(accent, Ui.lp(Ui.dp(c, 3), Ui.dp(c, 13)));
        row.addView(Ui.hspace(c, Ui.dp(c, 7)));
        TextView titleTv = Ui.text(c, title, 12.5f, Colors.Ink, true);
        titleTv.setLetterSpacing(0.02f);
        row.addView(titleTv);
        row.addView(Ui.hspace(c, Ui.dp(c, 6)));
        TextView tag = Ui.text(c, subtitle, 7f, 0xFF3B7CC4, false);
        tag.setLetterSpacing(0.04f);
        tag.setPadding(Ui.dp(c, 6), Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2));
        GradientDrawable tagBg = new GradientDrawable();
        tagBg.setColor(0xFFE3F0FF);
        tagBg.setCornerRadius(Ui.dp(c, 6));
        tag.setBackground(tagBg);
        row.addView(tag);
        row.addView(new View(c), Ui.lp(0, 1, 1f));
        if (action != null && onAction != null) {
            LinearLayout actionRow = Ui.row(c);
            actionRow.addView(Ui.text(c, action, 8.2f, 0xFF6C85A0, false));
            actionRow.addView(Ui.hspace(c, Ui.dp(c, 1)));
            actionRow.addView(Ui.icon(c, R.drawable.ic_arrow_right, 0xFF9AAEC4, 13f));
            actionRow.setPadding(Ui.dp(c, 5), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
            Ui.clickable(actionRow, onAction);
            row.addView(actionRow);
        }
        return row;
    }

    private View buildQuickEntries() {
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String[] labels = {"智能问答", "公司要闻", "学习中心", "员工活动"};
        int[] colors = {0xFF2F6FED, 0xFF7A5AF8, 0xFFFF8A2E, 0xFF16A6C9};
        int[] icons = {R.drawable.ic_auto_awesome, R.drawable.ic_campaign,
                R.drawable.ic_suggest_report, R.drawable.ic_directions_run};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            final String label = labels[i];
            LinearLayout item = Ui.column(c);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout iconBox = new FrameLayout(c);
            GradientDrawable boxBg = Ui.gradient(
                    new int[]{lighten(colors[i], 0.18f), colors[i]}, Ui.dp(c, 21),
                    GradientDrawable.Orientation.TL_BR);
            boxBg.setStroke(Ui.dp(c, 1), 0x33FFFFFF);
            iconBox.setBackground(boxBg);
            iconBox.setElevation(Ui.dp(c, 3));
            iconBox.addView(Ui.icon(c, icons[i], 0xFFFFFFFF, 19f),
                    new FrameLayout.LayoutParams(Ui.dp(c, 19), Ui.dp(c, 19), Gravity.CENTER));
            LinearLayout.LayoutParams iconLp = Ui.lp(Ui.dp(c, 40), Ui.dp(c, 40));
            iconLp.gravity = Gravity.CENTER_HORIZONTAL;
            item.addView(iconBox, iconLp);
            item.addView(Ui.space(c, Ui.dp(c, 5)));
            android.widget.TextView labelView = Ui.text(c, label, 8.1f, Colors.Ink, true);
            labelView.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams labelLp = Ui.wrapWrap();
            labelLp.gravity = Gravity.CENTER_HORIZONTAL;
            item.addView(labelView, labelLp);
            Ui.clickable(item, () -> {
                if (index == 0) {
                    onMessage.show("点击右上角图标进入智能问答");
                } else {
                    onMessage.show(label + "功能敬请期待");
                }
            });
            row.addView(item, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return row;
    }

    private static int lighten(int color, float amount) {
        int r = (int) (android.graphics.Color.red(color) + (255 - android.graphics.Color.red(color)) * amount);
        int g = (int) (android.graphics.Color.green(color) + (255 - android.graphics.Color.green(color)) * amount);
        int b = (int) (android.graphics.Color.blue(color) + (255 - android.graphics.Color.blue(color)) * amount);
        return android.graphics.Color.rgb(Math.min(255, r), Math.min(255, g), Math.min(255, b));
    }

    /**
     * 行情区域内使用 dp 作为文字单位，避免系统大字体把这一块整体撑高。
     */
    private TextView fixedText(String text, float sizeDp, int color, boolean bold) {
        TextView tv = Ui.text(c, text, sizeDp, color, bold);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp);
        tv.setIncludeFontPadding(false);
        tv.setLineSpacing(0f, 1.0f);
        return tv;
    }

    private View buildMarket() {
        LinearLayout col = Ui.column(c);
        col.addView(sectionTitle("汇率行情", "实时洞察", "数据说明",
                () -> onMessage.show("汇率为固定演示数据，当前展示美元、日元、欧元")));
        col.addView(Ui.space(c, Ui.dp(c, 6)));

        FrameLayout card = new FrameLayout(c);
        GradientDrawable cardBg = Ui.gradient(new int[]{0xFFDCEBFF, 0xFFF3F9FF, 0xFFFFFFFF}, Ui.dp(c, 16),
                GradientDrawable.Orientation.TL_BR);
        cardBg.setStroke(Ui.dp(c, 1), 0xFFC9DFF8);
        card.setBackground(cardBg);
        card.setElevation(Ui.dp(c, 2));
        card.setClipToOutline(true);

        // 右上角柔光
        View glow = new View(c);
        GradientDrawable glowBg = new GradientDrawable();
        glowBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowBg.setGradientRadius(Ui.dp(c, 70));
        glowBg.setColors(new int[]{0x66FFFFFF, 0x22FFFFFF, 0x00FFFFFF});
        glowBg.setShape(GradientDrawable.OVAL);
        glow.setBackground(glowBg);
        FrameLayout.LayoutParams glowLp = new FrameLayout.LayoutParams(Ui.dp(c, 110), Ui.dp(c, 80),
                Gravity.TOP | Gravity.END);
        glowLp.topMargin = Ui.dp(c, -36);
        glowLp.rightMargin = Ui.dp(c, -24);
        card.addView(glow, glowLp);

        LinearLayout list = Ui.column(c);
        for (int i = 0; i < MockData.rates.size(); i++) {
            Models.RateItem item = MockData.rates.get(i);
            list.addView(rateRow(item));
            if (i < MockData.rates.size() - 1) {
                View div = new View(c);
                div.setBackgroundColor(0x66D3E5FA);
                LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1));
                dlp.leftMargin = Ui.dp(c, 40);
                dlp.rightMargin = Ui.dp(c, 10);
                list.addView(div, dlp);
            }
        }

        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(card);
        return col;
    }

    private View rateRow(Models.RateItem m) {
        int trendColor = m.up ? Colors.UpRed : Colors.DownGreen;
        int trendSoft = m.up ? 0xFFFDECEC : 0xFFE6F6EE;

        LinearLayout body = Ui.row(c);
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.setBaselineAligned(false);
        body.setPadding(Ui.dp(c, 11), Ui.dp(c, 7), Ui.dp(c, 11), Ui.dp(c, 7));

        // 左侧：圆形币种徽标
        FrameLayout badge = new FrameLayout(c);
        GradientDrawable badgeBg = Ui.gradient(new int[]{0xFF3E96F0, 0xFF1565C9}, Ui.dp(c, 12),
                GradientDrawable.Orientation.TL_BR);
        badge.setBackground(badgeBg);
        badge.addView(Ui.text(c, m.symbol, 8.5f, 0xFFFFFFFF, true), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        body.addView(badge, Ui.lp(Ui.dp(c, 22), Ui.dp(c, 22)));
        body.addView(Ui.hspace(c, Ui.dp(c, 8)));

        // 币种名称
        TextView nameTv = Ui.text(c, m.name, 9.7f, Colors.Ink, false);
        nameTv.setSingleLine(true);
        body.addView(nameTv, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // 右侧：汇率 + 涨跌幅同一行
        TextView valueTv = Ui.text(c, m.value, 10.5f, trendColor, false);
        valueTv.setSingleLine(true);
        valueTv.setIncludeFontPadding(false);
        body.addView(valueTv);
        body.addView(Ui.hspace(c, Ui.dp(c, 5)));

        TextView changeTv = Ui.text(c, (m.up ? "↑ " : "↓ ") + m.percent, 7.5f, trendColor, false);
        changeTv.setSingleLine(true);
        changeTv.setGravity(Gravity.CENTER);
        changeTv.setPadding(Ui.dp(c, 5), Ui.dp(c, 2), Ui.dp(c, 5), Ui.dp(c, 2));
        GradientDrawable changeBg = new GradientDrawable();
        changeBg.setColor(trendSoft);
        changeBg.setCornerRadius(Ui.dp(c, 6));
        changeTv.setBackground(changeBg);
        body.addView(changeTv);
        return body;
    }

    private View buildNews() {
        LinearLayout col = Ui.column(c);
        col.addView(sectionTitle("公司新闻", "企业动态", null, null));
        col.addView(Ui.space(c, Ui.dp(c, 8)));
        FrameLayout card = new FrameLayout(c);
        GradientDrawable newsBg = Ui.gradient(new int[]{0xFFE3F0FF, 0xFFF4F9FF, 0xFFFFFFFF}, Ui.dp(c, 16),
                GradientDrawable.Orientation.TL_BR);
        newsBg.setStroke(Ui.dp(c, 1), 0xFFC9DFF8);
        card.setBackground(newsBg);
        card.setElevation(Ui.dp(c, 2));
        card.setClipToOutline(true);

        // 右上角柔光装饰
        View glow = new View(c);
        GradientDrawable glowBg = new GradientDrawable();
        glowBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowBg.setGradientRadius(Ui.dp(c, 70));
        glowBg.setColors(new int[]{0x66FFFFFF, 0x22FFFFFF, 0x00FFFFFF});
        glowBg.setShape(GradientDrawable.OVAL);
        glow.setBackground(glowBg);
        FrameLayout.LayoutParams glowLp = new FrameLayout.LayoutParams(Ui.dp(c, 110), Ui.dp(c, 80),
                Gravity.TOP | Gravity.END);
        glowLp.topMargin = Ui.dp(c, -36);
        glowLp.rightMargin = Ui.dp(c, -24);
        card.addView(glow, glowLp);

        // 右侧淡色装饰圆环
        View ring = new View(c);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(0x00000000);
        ringBg.setStroke(Ui.dp(c, 1), 0x3366A9EA);
        ring.setBackground(ringBg);
        FrameLayout.LayoutParams ringLp = new FrameLayout.LayoutParams(Ui.dp(c, 90), Ui.dp(c, 90),
                Gravity.CENTER_VERTICAL | Gravity.END);
        ringLp.rightMargin = Ui.dp(c, -38);
        card.addView(ring, ringLp);

        LinearLayout list = Ui.column(c);
        for (int i = 0; i < MockData.news.size(); i++) {
            Models.NewsItem item = MockData.news.get(i);
            list.addView(newsRow(item));
            if (i != MockData.news.size() - 1) {
                View div = new View(c);
                div.setBackgroundColor(0x80D3E5FA);
                LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1));
                dlp.leftMargin = Ui.dp(c, 96);
                dlp.rightMargin = Ui.dp(c, 15);
                list.addView(div, dlp);
            }
        }
        card.addView(list);
        col.addView(card);
        return col;
    }

    private View newsRow(Models.NewsItem item) {
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.TOP);
        row.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
        row.addView(newsThumbnail(item));
        row.addView(Ui.hspace(c, Ui.dp(c, 10)));

        LinearLayout col = Ui.column(c);
        LinearLayout meta = Ui.row(c);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        TextView cat = Ui.pill(c, item.category, 0xFFE7F1FC, 0xFF1E6FD0);
        cat.setTextSize(7f);
        cat.setPadding(Ui.dp(c, 5), Ui.dp(c, 2), Ui.dp(c, 5), Ui.dp(c, 2));
        meta.addView(cat);
        meta.addView(Ui.hspace(c, Ui.dp(c, 6)));
        meta.addView(Ui.text(c, item.date, 7.4f, Colors.InkTertiary, false));
        meta.addView(new View(c), Ui.lp(0, 1, 1f));
        LinearLayout info = Ui.row(c);
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.addView(Ui.icon(c, R.drawable.ic_clock, Colors.InkTertiary, 10f));
        info.addView(Ui.hspace(c, Ui.dp(c, 2)));
        info.addView(Ui.text(c, item.readMinutes + " 分钟阅读", 7.4f, Colors.InkTertiary, false));
        info.addView(Ui.hspace(c, Ui.dp(c, 8)));
        info.addView(Ui.icon(c, R.drawable.ic_thumb_up, Colors.InkTertiary, 10f));
        info.addView(Ui.hspace(c, Ui.dp(c, 2)));
        info.addView(Ui.text(c, String.valueOf(12 + item.id * 7), 7.4f, Colors.InkTertiary, false));
        meta.addView(info);
        col.addView(meta);
        col.addView(Ui.space(c, Ui.dp(c, 4)));
        TextView title = Ui.text(c, item.title, 9.7f, Colors.Ink, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setLineSpacing(Ui.sp(c, 2), 1f);
        col.addView(title);
        row.addView(col, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(Ui.hspace(c, Ui.dp(c, 4)));
        ImageView arrow = Ui.icon(c, R.drawable.ic_arrow_right, Colors.alpha(Colors.InkTertiary, 0.8f), 16);
        LinearLayout.LayoutParams al = (LinearLayout.LayoutParams) arrow.getLayoutParams();
        al.topMargin = Ui.dp(c, 18);
        row.addView(arrow, al);

        Ui.clickable(row, () -> showNewsDetail(item));
        return row;
    }

    private View newsThumbnail(Models.NewsItem item) {
        FrameLayout box = new FrameLayout(c);
        int soft = Ui.softColor(item.id + 1);
        int strong = Ui.strongColor(item.id + 1);
        GradientDrawable bg = Ui.gradient(new int[]{Colors.alpha(strong, 0.20f), Colors.alpha(soft, 0.55f)},
                Ui.dp(c, 16), GradientDrawable.Orientation.TL_BR);
        bg.setStroke(Ui.dp(c, 1), Colors.alpha(strong, 0.16f));
        box.setBackground(bg);
        box.setClipToOutline(true);

        FrameLayout circle = new FrameLayout(c);
        circle.setBackground(Ui.oval(0xFFFFFFFF));
        circle.setElevation(Ui.dp(c, 1));
        ImageView icon = new ImageView(c);
        icon.setImageResource(newsIcon(item.category));
        icon.setColorFilter(Ui.strongColor(item.id + 1));
        circle.addView(icon, new FrameLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22), Gravity.CENTER));
        FrameLayout.LayoutParams circleLp = new FrameLayout.LayoutParams(Ui.dp(c, 42), Ui.dp(c, 42), Gravity.CENTER);
        box.addView(circle, circleLp);

        box.setLayoutParams(Ui.lp(Ui.dp(c, 64), Ui.dp(c, 64)));
        return box;
    }

    @DrawableRes
    private int newsIcon(String category) {
        switch (category) {
            case "公司要闻": return R.drawable.ic_campaign;
            case "数字办公": return R.drawable.ic_auto_awesome;
            case "企业文化": return R.drawable.ic_directions_run;
            default: return R.drawable.ic_security;
        }
    }

    private void showNewsDetail(Models.NewsItem news) {
        BottomSheetDialog dialog = new BottomSheetDialog(c);
        LinearLayout root = Ui.column(c);
        root.setBackgroundColor(Colors.CardWhite);
        root.setPadding(Ui.dp(c, 22), Ui.dp(c, 8), Ui.dp(c, 22), Ui.dp(c, 28));

        LinearLayout meta = Ui.row(c);
        meta.addView(Ui.pill(c, news.category, Colors.BrandSoft, Colors.Brand));
        meta.addView(Ui.hspace(c, Ui.dp(c, 8)));
        meta.addView(Ui.text(c, news.date + " · " + news.readMinutes + " 分钟阅读", 8.1f, Colors.InkTertiary, false));
        root.addView(meta);
        root.addView(Ui.space(c, Ui.dp(c, 12)));

        TextView title = Ui.text(c, news.title, 16.3f, Colors.Ink, true);
        title.setLineSpacing(Ui.sp(c, 8), 1f);
        root.addView(title);
        root.addView(Ui.space(c, Ui.dp(c, 12)));

        TextView summary = Ui.text(c, news.summary, 10.5f, Colors.InkSecondary, false);
        summary.setLineSpacing(Ui.sp(c, 6), 1f);
        root.addView(summary);
        root.addView(Ui.space(c, Ui.dp(c, 18)));

        View div = new View(c);
        div.setBackgroundColor(Colors.Line);
        root.addView(div, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1)));
        root.addView(Ui.space(c, Ui.dp(c, 18)));

        String[] paragraphs = news.body.split("\n\n");
        for (String p : paragraphs) {
            TextView tv = Ui.text(c, p.trim(), 11.6f, Colors.Ink, false);
            tv.setLineSpacing(Ui.sp(c, 7), 1f);
            LinearLayout.LayoutParams lp = Ui.matchWrap();
            lp.bottomMargin = Ui.dp(c, 13);
            root.addView(tv, lp);
        }
        root.addView(Ui.space(c, Ui.dp(c, 6)));

        LinearLayout fav = Ui.row(c);
        fav.setBackground(Ui.roundRect(Colors.AppBg, Ui.dp(c, 14)));
        fav.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12));
        TextView favText = Ui.text(c, "收藏这篇内容", 10f, Colors.Brand, true);
        fav.addView(favText, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fav.addView(Ui.icon(c, R.drawable.ic_arrow_outward, Colors.Brand, 17));
        Ui.clickable(fav, () -> onMessage.show("已收藏《" + news.title + "》"));
        root.addView(fav, Ui.matchWrap());

        dialog.setContentView(root);
        dialog.show();
    }

    /** Simple sparkline chart view. */
    public static class SparklineView extends View {
        private final float[] values;
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint whitePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public SparklineView(Context context, float[] values) {
            super(context);
            this.values = values;
            linePaint.setColor(Colors.UpRed);
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(Ui.dp(context, 2f));
            linePaint.setStrokeCap(Paint.Cap.ROUND);
            linePaint.setStrokeJoin(Paint.Join.ROUND);
            dotPaint.setColor(Colors.UpRed);
            dotPaint.setStyle(Paint.Style.FILL);
            whitePaint.setColor(0xFFFFFFFF);
            whitePaint.setStyle(Paint.Style.FILL);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (values == null || values.length < 2) return;
            float w = getWidth();
            float h = getHeight();
            float inset = Ui.dp(getContext(), 7);
            float available = h - inset * 2;
            float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
            for (float v : values) { min = Math.min(min, v); max = Math.max(max, v); }
            float range = Math.max(max - min, 0.01f);
            float stepX = w / (values.length - 1);

            Path path = new Path();
            for (int i = 0; i < values.length; i++) {
                float x = i * stepX;
                float y = inset + available * (1f - (values[i] - min) / range);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            Path fill = new Path(path);
            fill.lineTo(w, h);
            fill.lineTo(0, h);
            fill.close();
            fillPaint.setShader(new android.graphics.LinearGradient(0, inset, 0, h,
                    Colors.alpha(Colors.UpRed, 0.16f), 0x00D64545, android.graphics.Shader.TileMode.CLAMP));
            canvas.drawPath(fill, fillPaint);
            canvas.drawPath(path, linePaint);

            float endY = inset + available * (1f - (values[values.length - 1] - min) / range);
            canvas.drawCircle(w, endY, Ui.dp(getContext(), 5.5f), whitePaint);
            canvas.drawCircle(w, endY, Ui.dp(getContext(), 3.5f), dotPaint);
        }
    }
}
