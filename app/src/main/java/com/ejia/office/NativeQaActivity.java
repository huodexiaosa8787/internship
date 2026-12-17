package com.ejia.office;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.ScrollingMovementMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.ejia.office.qa.QaApi;
import com.ejia.office.qa.QaMarkdown;
import com.ejia.office.ui.components.FlowLayout;
import com.ejia.office.ui.components.TypingDotsView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 原生智能问答页面：功能与页面结构对齐 H5 版（assets/ai），接口统一走 QaApi。
 */
public class NativeQaActivity extends ComponentActivity {
    private static final int NAVY = 0xFF082B4A;
    private static final int NAVY2 = 0xFF0A3859;
    private static final int BRAND = 0xFF0B5B84;
    private static final int BRAND_STRONG = 0xFF0A4D70;
    private static final int INK = 0xFF152238;
    private static final int INK2 = 0xFF66758C;
    private static final int INK3 = 0xFF98A5B7;
    private static final int LINE = 0xFFE5EBF2;
    private static final int LINE_SOFT = 0xFFEFF3F8;
    private static final int BG = 0xFFF4F7FB;
    private static final int BLUE_SOFT = 0xFFE8F1FE;
    private static final int ORANGE_SOFT = 0xFFFDF0E4;
    private static final int TEAL_SOFT = 0xFFE4F5F3;
    private static final int PURPLE_SOFT = 0xFFF0EDFB;

    private static final String[][] SUGGESTIONS = {
            {"差旅报销需要准备哪些材料？", "blue", "ic_suggest_doc"},
            {"帮我写一份本周工作周报。", "orange", "ic_suggest_edit"},
            {"今天上证指数表现如何？", "teal", "ic_suggest_chart"},
            {"公司最近有什么新闻？", "purple", "ic_suggest_news"}
    };
    private static final String[] SUGGESTION_LABELS = {
            "差旅报销需要准备哪些材料？", "帮我写一份本周工作周报",
            "今天的上证指数表现如何？", "公司最近有什么新闻？"
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private float density;

    private FrameLayout root;
    private View statusScrim;
    private View headerView;
    private ScrollView chatScroll;
    private LinearLayout chatContent;
    private LinearLayout welcomeSection;
    private LinearLayout messagesContainer;
    private LinearLayout composerWrap;
    private LinearLayout composerInner;
    private LinearLayout composerBox;
    private EditText input;
    private FrameLayout sendBtn;
    private ImageView sendIcon;
    private ImageView stopIcon;

    private FrameLayout drawerRoot;
    private View drawerScrim;
    private LinearLayout drawerPanel;
    private LinearLayout drawerHeaderView;
    private TextView drawerFooter;
    private int drawerFooterPadBottom;
    private LinearLayout sessionListContainer;
    private ScrollView sessionScroll;
    private TextView historyCountBadge;
    private TextView welcomeHistoryCount;
    private View historyDot;

    private TextView toastView;
    private Runnable toastHideTask;

    private final List<QaApi.SessionSummary> sessions = new ArrayList<>();
    private QaApi.SessionDetail current = blankSession();
    private boolean streaming = false;
    private QaApi.StreamHandle streamHandle;
    private QaApi.Message streamingMessage;
    private boolean openingSession = false;
    private boolean drawerOpen = false;
    private boolean keyboardVisible = false;
    private int imeHeight = 0;
    private int baseBottomMargin = 0;

    private static QaApi.SessionDetail blankSession() {
        QaApi.SessionDetail session = new QaApi.SessionDetail();
        session.id = "";
        session.title = "新会话";
        session.createdAt = 0;
        session.updatedAt = 0;
        return session;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        QaApi.init(this);
        density = getResources().getDisplayMetrics().density;

        SystemBarStyle navigationBarStyle = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
                ? SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                : SystemBarStyle.dark(NAVY);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), navigationBarStyle);

        root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        LinearLayout app = new LinearLayout(this);
        app.setOrientation(LinearLayout.VERTICAL);
        app.setBackgroundColor(BG);
        root.addView(app, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        statusScrim = new View(this);
        statusScrim.setBackgroundColor(NAVY);
        FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, Gravity.TOP);
        root.addView(statusScrim, scrimLp);

        app.addView(buildHeader());

        FrameLayout viewport = new FrameLayout(this);
        app.addView(viewport, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        chatScroll = new ScrollView(this);
        chatScroll.setFillViewport(true);
        GradientDrawable scrollBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x85CFE6F3, 0x00CFE6F3});
        scrollBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        scrollBg.setGradientRadius(getResources().getDisplayMetrics().heightPixels * 0.48f);
        scrollBg.setColors(new int[]{0x85CFE6F3, 0x00CFE6F3});
        chatScroll.setBackground(scrollBg);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatScroll.setClipToPadding(false);
        chatScroll.setPadding(0, 0, 0, dp(4));
        chatContent = new LinearLayout(this);
        chatContent.setOrientation(LinearLayout.VERTICAL);
        chatContent.setPadding(dp(15), dp(8), dp(15), 0);
        chatScroll.addView(chatContent, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        viewport.addView(chatScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        welcomeSection = buildWelcome();
        chatContent.addView(welcomeSection);

        messagesContainer = new LinearLayout(this);
        messagesContainer.setOrientation(LinearLayout.VERTICAL);
        chatContent.addView(messagesContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        composerWrap = buildComposer();
        app.addView(composerWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildDrawer();
        buildToast();
        setContentView(root);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            statusScrim.getLayoutParams().height = systemBars.top;
            statusScrim.requestLayout();
            headerView.setPadding(dp(12), dp(9), dp(12), dp(9));
            headerView.setMinimumHeight(dp(62));
            ((LinearLayout.LayoutParams) headerView.getLayoutParams()).topMargin = systemBars.top;
            headerView.requestLayout();
            imeHeight = ime.bottom;
            keyboardVisible = ime.bottom > systemBars.bottom;
            int bottomPad = dp(8) + (keyboardVisible ? Math.max(0, ime.bottom - systemBars.bottom) : systemBars.bottom);
            composerInner.setPadding(dp(14), dp(7), dp(14), bottomPad);
            drawerHeaderView.setPadding(dp(15), dp(16) + systemBars.top, dp(15), dp(14));
            drawerFooterPadBottom = dp(14) + systemBars.bottom;
            drawerFooter.setPadding(dp(16), dp(10), dp(16), drawerFooterPadBottom);
            if (keyboardVisible) scrollToBottom(true);
            return insets;
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerOpen) {
                    closeDrawer();
                } else {
                    finish();
                }
            }
        });

        renderChat();
        setComposerStreaming(false);
        refreshSessions();
        QaApi.createSession(new QaApi.Callback<QaApi.SessionDetail>() {
            @Override
            public void onSuccess(QaApi.SessionDetail detail) {
                if (current.id.isEmpty() && current.messages.isEmpty() && detail != null) {
                    current.id = detail.id;
                    current.title = detail.title == null ? "新会话" : detail.title;
                    current.createdAt = detail.createdAt;
                    current.updatedAt = detail.updatedAt;
                }
            }

            @Override
            public void onError(Exception error) {
                // 新建会话失败不阻塞页面，发送消息时会再次尝试。
            }
        });
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private int sp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                getResources().getDisplayMetrics()));
    }

    private GradientDrawable roundRect(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable roundRectStroke(int color, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable d = roundRect(color, radiusDp);
        d.setStroke(dp(strokeDp), strokeColor);
        return d;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    private void setRipple(View view, android.graphics.drawable.Drawable content, int rippleColor) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null));
    }

    private TextView textView(String text, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTextColor(color);
        tv.setIncludeFontPadding(true);
        if (bold) tv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return tv;
    }

    private ImageView iconView(int resId, int tint, float sizeDp) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        int s = dp(sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return iv;
    }

    // ===================== Header =====================
    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(62));
        header.setPadding(dp(12), dp(9), dp(12), dp(9));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{NAVY, NAVY2, 0xFF0A465F});
        header.setBackground(bg);
        header.setElevation(dp(4));
        headerView = header;

        // Back button
        FrameLayout back = new FrameLayout(this);
        setRipple(back, oval(0x1AFFFFFF), 0x33FFFFFF);
        back.setContentDescription("返回 员工");
        back.addView(iconView(R.drawable.ic_chevron_left, 0xFFFFFFFF, 20f),
                new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(34), dp(34)));

        header.addView(hSpace(dp(9)));

        // Brand
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setMinimumWidth(0);

        FrameLayout mark = new FrameLayout(this);
        GradientDrawable markBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x33FFFFFF, 0x14FFFFFF});
        markBg.setCornerRadius(dp(11));
        markBg.setStroke(dp(1), 0x29FFFFFF);
        mark.setBackground(markBg);
        mark.addView(iconView(R.drawable.ic_sparkle, 0xFFFFFFFF, 18f),
                new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        brand.addView(mark, new LinearLayout.LayoutParams(dp(34), dp(34)));

        brand.addView(hSpace(dp(9)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setMinimumWidth(0);
        TextView title = textView("智能问答", 11.6f, Color.WHITE, true);
        title.setLetterSpacing(0.01f);
        copy.addView(title);

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(oval(0xFF55D7B1));
        statusRow.addView(dot, new LinearLayout.LayoutParams(dp(4), dp(4)));
        statusRow.addView(hSpace(dp(4)));
        TextView statusText = textView("企业知识库 · 在线", 7.4f, 0x94FFFFFF, false);
        statusText.setSingleLine(true);
        statusRow.addView(statusText);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(1);
        copy.addView(statusRow, statusLp);
        brand.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Menu button
        FrameLayout menu = new FrameLayout(this);
        setRipple(menu, oval(0x1AFFFFFF), 0x33FFFFFF);
        menu.setContentDescription("打开菜单");
        menu.addView(iconView(R.drawable.ic_menu, 0xFFFFFFFF, 19f),
                new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));
        historyDot = new View(this);
        historyDot.setBackground(oval(0xFFE8B86A));
        historyDot.setVisibility(View.GONE);
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(5), dp(5), Gravity.TOP | Gravity.END);
        dotLp.topMargin = dp(5);
        dotLp.rightMargin = dp(5);
        menu.addView(historyDot, dotLp);
        menu.setOnClickListener(v -> openDrawer());
        header.addView(menu, new LinearLayout.LayoutParams(dp(34), dp(34)));
        return header;
    }

    private View hSpace(int widthPx) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(widthPx, 1));
        return v;
    }

    private View vSpace(int heightPx) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, heightPx));
        return v;
    }

    // ===================== Welcome =====================
    private LinearLayout buildWelcome() {
        LinearLayout welcome = new LinearLayout(this);
        welcome.setOrientation(LinearLayout.VERTICAL);
        welcome.setPadding(dp(3), dp(6), dp(3), dp(10));

        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(2);
        TextView title = textView("你好，我是员工智能助手", 12.5f, INK, true);
        welcome.addView(title, titleLp);

        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(7);
        TextView desc = textView("熟悉企业制度与办公流程，也可以帮你整理思路、撰写材料。今天想聊点什么？", 9.7f, INK2, false);
        desc.setLineSpacing(dp(3), 1.2f);
        desc.setMaxWidth(dp(330));
        welcome.addView(desc, descLp);

        // Suggestion label
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(22);
        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        labelRow.addView(textView("试试这样问", 8.1f, INK2, false));
        labelRow.addView(hSpace(dp(7)));
        TextView demo = textView("演示版", 7f, 0xFF9B6C26, false);
        demo.setPadding(dp(5), dp(2), dp(5), dp(2));
        demo.setBackground(roundRect(0xFFFBF2DF, 5));
        labelRow.addView(demo);
        welcome.addView(labelRow, labelLp);

        // Suggestion grid
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.topMargin = dp(9);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 2; col++) {
                int idx = row * 2 + col;
                View card = buildSuggestionCard(idx);
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (col == 0) cardLp.rightMargin = dp(4);
                else cardLp.leftMargin = dp(4);
                if (row == 0) cardLp.bottomMargin = dp(4);
                else cardLp.topMargin = dp(4);
                line.addView(card, cardLp);
            }
            if (row == 1) {
                LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lineLp.topMargin = dp(1);
                grid.addView(line, lineLp);
            } else {
                grid.addView(line);
            }
        }
        welcome.addView(grid, gridLp);

        // Welcome history button
        LinearLayout.LayoutParams histLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        histLp.topMargin = dp(18);
        histLp.bottomMargin = dp(2);
        histLp.gravity = Gravity.CENTER_HORIZONTAL;
        LinearLayout historyBtn = new LinearLayout(this);
        historyBtn.setOrientation(LinearLayout.HORIZONTAL);
        historyBtn.setGravity(Gravity.CENTER_VERTICAL);
        historyBtn.setPadding(dp(11), dp(7), dp(11), dp(7));
        historyBtn.setBackground(roundRect(0x00FFFFFF, 9));
        historyBtn.addView(iconView(R.drawable.ic_history_stroke, INK2, 14f));
        historyBtn.addView(hSpace(dp(5)));
        historyBtn.addView(textView("查看历史会话", 8.1f, INK2, false));
        historyBtn.addView(hSpace(dp(5)));
        welcomeHistoryCount = textView("0", 7f, BRAND, true);
        welcomeHistoryCount.setGravity(Gravity.CENTER);
        welcomeHistoryCount.setMinWidth(dp(17));
        welcomeHistoryCount.setPadding(dp(4), 0, dp(4), 0);
        welcomeHistoryCount.setBackground(roundRect(0xFFE8EFF6, 9));
        welcomeHistoryCount.setIncludeFontPadding(false);
        welcomeHistoryCount.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(17));
        welcomeHistoryCount.setLayoutParams(countLp);
        historyBtn.addView(welcomeHistoryCount);
        historyBtn.setOnClickListener(v -> openDrawer());
        welcome.addView(historyBtn, histLp);

        return welcome;
    }

    private View buildSuggestionCard(int index) {
        String prompt = SUGGESTIONS[index][0];
        String colorName = SUGGESTIONS[index][1];
        int iconRes;
        int iconColor;
        int iconBg;
        switch (colorName) {
            case "blue":
                iconRes = R.drawable.ic_suggest_receipt;
                iconColor = 0xFF326FD6;
                iconBg = BLUE_SOFT;
                break;
            case "orange":
                iconRes = R.drawable.ic_suggest_report;
                iconColor = 0xFFC67525;
                iconBg = ORANGE_SOFT;
                break;
            case "teal":
                iconRes = R.drawable.ic_suggest_trend;
                iconColor = 0xFF0B827D;
                iconBg = TEAL_SOFT;
                break;
            default:
                iconRes = R.drawable.ic_suggest_news2;
                iconColor = 0xFF6653C2;
                iconBg = PURPLE_SOFT;
                break;
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setMinimumHeight(dp(90));
        card.setPadding(dp(11), dp(11), dp(11), dp(11));
        GradientDrawable bg = roundRectStroke(0xDBFFFFFF, 15, LINE, 1);
        card.setBackground(bg);
        card.setElevation(dp(0.5f));

        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(roundRect(iconBg, 8));
        iconBox.addView(iconView(iconRes, iconColor, 15f),
                new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
        card.addView(iconBox, new LinearLayout.LayoutParams(dp(27), dp(27)));

        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textLp.topMargin = dp(8);
        TextView label = textView(SUGGESTION_LABELS[index], 8.9f, 0xFF2D3C52, false);
        label.setLineSpacing(dp(2), 1.15f);
        label.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        card.addView(label, textLp);
        card.setClickable(true);
        card.setOnClickListener(v -> {
            if (!streaming) sendMessage(prompt);
        });
        return card;
    }

    // ===================== Messages =====================
    private LinearLayout streamingBubble;
    private View streamingCursor;

    private void renderChat() {
        boolean hasMessages = !current.messages.isEmpty();
        welcomeSection.setVisibility(hasMessages ? View.GONE : View.VISIBLE);
        messagesContainer.removeAllViews();
        streamingBubble = null;
        streamingCursor = null;
        if (!hasMessages) {
            updateHistoryBadge();
            return;
        }

        messagesContainer.addView(buildConversationStart(current.createdAt));
        for (int i = 0; i < current.messages.size(); i++) {
            QaApi.Message message = current.messages.get(i);
            View row = message.role.equals("user")
                    ? buildUserMessage(message)
                    : buildAssistantMessage(message, i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(18);
            messagesContainer.addView(row, lp);
        }
        updateHistoryBadge();
    }

    private View buildConversationStart(long timestamp) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View leftLine = new View(this);
        GradientDrawable leftBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00DFE7F0, 0xFFDFE7F0});
        leftLine.setBackground(leftBg);
        row.addView(leftLine, new LinearLayout.LayoutParams(0, dp(1), 1f));
        row.addView(hSpace(dp(8)));
        row.addView(textView(formatSessionDate(timestamp), 7.4f, INK3, false));
        row.addView(hSpace(dp(8)));
        View rightLine = new View(this);
        GradientDrawable rightBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFFDFE7F0, 0x00DFE7F0});
        rightLine.setBackground(rightBg);
        row.addView(rightLine, new LinearLayout.LayoutParams(0, dp(1), 1f));
        return row;
    }

    private View buildUserMessage(QaApi.Message message) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(dp(36), 0, 0, 0);
        TextView bubble = textView(message.content, 10.5f, Color.WHITE, false);
        bubble.setIncludeFontPadding(false);
        bubble.setLineSpacing(dp(2), 1.1f);
        bubble.setPadding(dp(13), dp(10), dp(13), dp(10));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0C5F87, 0xFF0A5078});
        float[] radii = {dp(15), dp(15), dp(15), dp(15), dp(5), dp(5), dp(15), dp(15)};
        bg.setCornerRadii(radii);
        bubble.setBackground(bg);
        bubble.setElevation(dp(3));
        bubble.setMaxWidth(Math.round(getResources().getDisplayMetrics().widthPixels * 0.76f));
        row.addView(bubble, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private View buildAssistantMessage(QaApi.Message message, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setPadding(0, 0, dp(4), 0);

        FrameLayout avatar = new FrameLayout(this);
        GradientDrawable avatarBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{NAVY, BRAND});
        avatarBg.setCornerRadius(dp(9));
        avatar.setBackground(avatarBg);
        avatar.setElevation(dp(2));
        avatar.addView(iconView(R.drawable.ic_sparkle, 0xFFFFFFFF, 14f),
                new FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER));
        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        avatarLp.topMargin = dp(1);
        row.addView(avatar, avatarLp);
        row.addView(hSpace(dp(9)));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setMinimumWidth(0);

        // Meta
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.setPadding(dp(2), 0, 0, 0);
        meta.addView(textView("员工智能助手", 7.7f, BRAND, true));
        meta.addView(hSpace(dp(6)));
        meta.addView(textView("·", 7.4f, INK3, false));
        meta.addView(hSpace(dp(6)));
        String stoppedLabel = message.stopped ? " · 已停止" : "";
        meta.addView(textView(formatClock(message.ts) + stoppedLabel, 7.4f, INK3, false));
        body.addView(meta);

        // Bubble
        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setMinimumWidth(dp(102));
        bubble.setPadding(dp(13), dp(11), dp(13), dp(11));
        GradientDrawable bubbleBg = roundRectStroke(Color.WHITE, 15, 0xFFE4EBF3, 1);
        bubbleBg.setCornerRadii(new float[]{
                dp(4), dp(4), dp(15), dp(15), dp(15), dp(15), dp(15), dp(15)});
        bubble.setBackground(bubbleBg);
        bubble.setElevation(dp(1));
        LinearLayout.LayoutParams bubbleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bubbleLp.topMargin = dp(5);
        body.addView(bubble, bubbleLp);

        if (message.streaming) {
            streamingBubble = bubble;
            fillStreamingBubble(bubble, message);
        } else {
            fillAssistantBubble(bubble, message.content);
        }

        // Copy button
        if (!message.streaming && !TextUtils.isEmpty(message.content.trim())) {
            final int copyIndex = index;
            LinearLayout tools = new LinearLayout(this);
            tools.setOrientation(LinearLayout.HORIZONTAL);
            tools.setGravity(Gravity.CENTER_VERTICAL);
            tools.setPadding(dp(2), dp(4), dp(2), dp(4));
            LinearLayout.LayoutParams toolsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            toolsLp.topMargin = dp(2);
            LinearLayout copyBtn = new LinearLayout(this);
            copyBtn.setOrientation(LinearLayout.HORIZONTAL);
            copyBtn.setGravity(Gravity.CENTER_VERTICAL);
            copyBtn.setPadding(dp(7), dp(4), dp(7), dp(4));
            copyBtn.setBackground(roundRect(0x00000000, 7));
            copyBtn.addView(iconView(R.drawable.ic_copy_stroke, INK2, 12f));
            copyBtn.addView(hSpace(dp(3)));
            copyBtn.addView(textView("复制", 7.7f, INK2, false));
            copyBtn.setClickable(true);
            copyBtn.setOnClickListener(v -> copyAssistantMessage(copyIndex));
            tools.addView(copyBtn);
            body.addView(tools, toolsLp);
        }

        // Followups
        if (!message.streaming && message.suggestions != null && !message.suggestions.isEmpty()) {
            FlowLayout followups = new FlowLayout(this);
            followups.setGaps(dp(6), dp(6));
            LinearLayout.LayoutParams flowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flowLp.topMargin = dp(8);
            for (String suggestion : message.suggestions) {
                TextView chip = textView(suggestion, 8.1f, BRAND, false);
                chip.setPadding(dp(9), dp(5), dp(9), dp(5));
                chip.setBackground(roundRectStroke(0xFFF8FBFD, 9, 0xFFDFEAF3, 1));
                chip.setMaxLines(3);
                chip.setEllipsize(TextUtils.TruncateAt.END);
                chip.setClickable(true);
                chip.setOnClickListener(v -> {
                    if (!streaming) sendMessage(suggestion);
                });
                followups.addView(chip, new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            body.addView(followups, flowLp);
        }

        row.addView(body, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void fillAssistantBubble(LinearLayout bubble, String content) {
        bubble.removeAllViews();
        TextView md = new TextView(this);
        md.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f);
        md.setTextColor(0xFF243247);
        md.setLineSpacing(dp(2), 1.08f);
        md.setText(QaMarkdown.render(content));
        bubble.addView(md);
    }

    private void fillStreamingBubble(LinearLayout bubble, QaApi.Message message) {
        bubble.removeAllViews();
        String content = message.content == null ? "" : message.content;
        if (content.trim().isEmpty()) {
            LinearLayout typing = new LinearLayout(this);
            typing.setOrientation(LinearLayout.HORIZONTAL);
            typing.setGravity(Gravity.CENTER_VERTICAL);
            typing.setMinimumHeight(dp(18));
            TypingDotsView dots = new TypingDotsView(this);
            typing.addView(dots, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            typing.addView(hSpace(dp(9)));
            TextView label = textView(message.statusLabel == null ? "正在理解你的问题…" : message.statusLabel,
                    8.1f, INK3, false);
            label.setSingleLine(true);
            label.setTag("thinkingLabel");
            typing.addView(label);
            bubble.addView(typing);
            streamingCursor = null;
            return;
        }
        String streamingText = content.replace("*", "");
        streamingText = streamingText.replaceAll("\\n(?:\\d+[.、]?|[-•])\\s*$", "");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        TextView md = new TextView(this);
        md.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f);
        md.setTextColor(0xFF243247);
        md.setLineSpacing(dp(2), 1.08f);
        md.setText(QaMarkdown.render(streamingText));
        row.addView(md, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View cursor = new View(this);
        cursor.setBackground(roundRect(BRAND, 1));
        LinearLayout.LayoutParams cursorLp = new LinearLayout.LayoutParams(dp(2), sp(15));
        cursorLp.leftMargin = dp(2);
        row.addView(cursor, cursorLp);
        bubble.addView(row);
        streamingCursor = cursor;
        startCursorBlink(cursor);
    }

    private void startCursorBlink(View cursor) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(cursor, View.ALPHA, 1f, 0f);
        animator.setDuration(900);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.start();
    }

    private void setThinkingLabel(String label) {
        if (streamingMessage != null) streamingMessage.statusLabel = label;
        if (streamingBubble == null) return;
        View tag = streamingBubble.findViewWithTag("thinkingLabel");
        if (tag instanceof TextView) ((TextView) tag).setText(label);
    }

    private void updateStreamingBubble() {
        if (streamingBubble == null || streamingMessage == null) return;
        boolean stick = isNearBottom();
        fillStreamingBubble(streamingBubble, streamingMessage);
        if (stick) scrollToBottom(false);
    }

    // ===================== Composer =====================
    private LinearLayout buildComposer() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(0xF7F4F7FB);

        View topLine = new View(this);
        topLine.setBackgroundColor(0xB3E2E9F1);
        wrap.addView(topLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(14), dp(7), dp(14), dp(8));
        composerInner = inner;
        wrap.addView(inner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        composerBox = new LinearLayout(this);
        composerBox.setOrientation(LinearLayout.HORIZONTAL);
        composerBox.setGravity(Gravity.BOTTOM);
        composerBox.setPadding(dp(14), dp(5), dp(7), dp(5));
        GradientDrawable boxBg = roundRectStroke(Color.WHITE, 17, 0xFFDCE5EF, 1);
        composerBox.setBackground(boxBg);
        composerBox.setElevation(dp(1));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxLp.topMargin = dp(7);
        inner.addView(composerBox, boxLp);

        input = new EditText(this);
        input.setBackground(null);
        input.setHint("问问制度、流程，或让我帮你写点什么…");
        input.setHintTextColor(0xFF9AA8BA);
        input.setTextColor(INK);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(false);
        input.setMaxLines(4);
        input.setMinHeight(dp(25));
        input.setMaxHeight(dp(100));
        input.setPadding(0, dp(3), 0, dp(3));
        input.setVerticalScrollBarEnabled(false);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                updateSendState();
            }
        });
        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_UNSPECIFIED
                    || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN);
            if (enter && !streaming) {
                String text = input.getText().toString().trim();
                if (!text.isEmpty()) {
                    sendMessage(input.getText().toString());
                }
                return true;
            }
            return false;
        });
        input.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP && !keyboardVisible) {
                input.postDelayed(() -> scrollToBottom(false), 260);
            }
            return false;
        });
        composerBox.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        composerBox.addView(hSpace(dp(7)));

        sendBtn = new FrameLayout(this);
        sendBtn.setContentDescription("发送消息");
        sendBtn.setClipToOutline(true);
        sendBtn.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        sendIcon = iconView(R.drawable.ic_send_up, Color.WHITE, 16f);
        sendBtn.addView(sendIcon, new FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER));
        stopIcon = new ImageView(this);
        stopIcon.setImageResource(R.drawable.ic_stop);
        stopIcon.setColorFilter(Color.WHITE);
        stopIcon.setVisibility(View.GONE);
        sendBtn.addView(stopIcon, new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
        sendBtn.setEnabled(false);
        sendBtn.setOnClickListener(v -> {
            if (streaming) {
                stopStreaming(false);
            } else {
                sendMessage(input.getText().toString());
            }
        });
        composerBox.addView(sendBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout.LayoutParams disclaimerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        disclaimerLp.topMargin = dp(6);
        TextView disclaimer = textView("内容由 AI 生成，仅供内部参考 · 演示数据", 7f, 0xFF9AA6B6, false);
        disclaimer.setGravity(Gravity.CENTER);
        inner.addView(disclaimer, disclaimerLp);
        return wrap;
    }

    private void updateSendState() {
        boolean hasInput = input != null && !input.getText().toString().trim().isEmpty();
        if (streaming) {
            sendBtn.setEnabled(true);
            sendBtn.setContentDescription("停止生成");
            return;
        }
        sendBtn.setEnabled(hasInput);
        sendBtn.setContentDescription(hasInput ? "发送消息" : "请输入问题后发送");
    }

    private void setComposerStreaming(boolean isStreaming) {
        streaming = isStreaming;
        if (sendIcon != null) sendIcon.setVisibility(isStreaming ? View.GONE : View.VISIBLE);
        if (stopIcon != null) stopIcon.setVisibility(isStreaming ? View.VISIBLE : View.GONE);
        GradientDrawable bg;
        if (isStreaming) {
            bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF16425A, 0xFF0A344C});
            bg.setShape(GradientDrawable.OVAL);
            sendBtn.setAlpha(1f);
            sendBtn.setElevation(dp(3));
        } else {
            boolean hasInput = !input.getText().toString().trim().isEmpty();
            if (hasInput) {
                bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{0xFF0D6B96, BRAND});
                bg.setShape(GradientDrawable.OVAL);
                sendBtn.setAlpha(1f);
                sendBtn.setElevation(dp(3));
            } else {
                bg = oval(0xFFC7D3DF);
                sendBtn.setAlpha(0.8f);
                sendBtn.setElevation(0);
            }
        }
        sendBtn.setBackground(bg);
        updateSendState();
    }

    // ===================== Send / Stream =====================
    private void sendMessage(String rawPrompt) {
        if (streaming) return;
        final String prompt = rawPrompt == null ? "" : rawPrompt.trim();
        if (prompt.isEmpty()) {
            showToast("先输入一个问题吧");
            return;
        }

        if (current.id.isEmpty()) {
            QaApi.createSession(new QaApi.Callback<QaApi.SessionDetail>() {
                @Override
                public void onSuccess(QaApi.SessionDetail detail) {
                    if (streamingMessage != null) return;
                    current.id = detail.id;
                    current.title = detail.title == null ? "新会话" : detail.title;
                    current.createdAt = detail.createdAt;
                    current.updatedAt = detail.updatedAt;
                    if (!streaming && current.messages.isEmpty()) {
                        doSend(prompt);
                    }
                }

                @Override
                public void onError(Exception error) {
                    if (!streaming) showToast("创建会话失败，请稍后重试");
                }
            });
            return;
        }
        doSend(prompt);
    }

    private void doSend(String prompt) {
        if (streaming) return;
        long timestamp = System.currentTimeMillis();
        if (current.messages.isEmpty()) {
            current.title = titleFromPrompt(prompt);
            current.createdAt = timestamp;
        }
        current.updatedAt = timestamp;
        current.messages.add(new QaApi.Message("user", prompt, timestamp));
        QaApi.Message placeholder = new QaApi.Message("assistant", "", timestamp);
        placeholder.streaming = true;
        placeholder.statusLabel = "正在理解你的问题…";
        current.messages.add(placeholder);
        streamingMessage = placeholder;

        input.setText("");
        hideKeyboard();
        renderChat();
        setComposerStreaming(true);
        scrollToBottom(true);

        startStream(current.id, prompt, placeholder);
    }

    private void startStream(String sessionId, String prompt, QaApi.Message placeholder) {
        QaApi.StreamHandle handle = QaApi.streamChat(sessionId, prompt, new QaApi.StreamCallbacks() {
            @Override
            public void onStatus(String label) {
                if (streamingMessage != placeholder) return;
                setThinkingLabel(label);
            }

            @Override
            public void onDelta(String piece) {
                if (streamingMessage != placeholder) return;
                placeholder.content += piece;
                updateStreamingBubble();
            }

            @Override
            public void onDone(String content, List<String> suggestions) {
                if (streamingMessage != placeholder) return;
                finishStream(placeholder, content, suggestions, false);
            }

            @Override
            public void onError(Exception error) {
                if (streamingMessage != placeholder) return;
                finishWithError(placeholder, "回答生成失败，请稍后重试");
            }
        });
        if (streamingMessage == placeholder) {
            streamHandle = handle;
        }
    }

    private void finishStream(QaApi.Message placeholder, String content, List<String> suggestions, boolean error) {
        streaming = false;
        streamHandle = null;
        streamingMessage = null;
        placeholder.streaming = false;
        placeholder.stopped = error;
        if (content != null && !content.isEmpty()) placeholder.content = content;
        if (!error && suggestions != null) {
            placeholder.suggestions = new ArrayList<>(suggestions);
        } else {
            placeholder.suggestions = new ArrayList<>();
        }
        placeholder.statusLabel = null;
        if (error && placeholder.content.trim().isEmpty()) {
            placeholder.content = "回答生成失败，请稍后重试";
        }
        current.updatedAt = System.currentTimeMillis();
        setComposerStreaming(false);
        renderChat();
        scrollToBottom(true);
        if (error) showToast("回答生成失败，请稍后重试");
        refreshSessions();
    }

    private void finishWithError(QaApi.Message placeholder, String message) {
        finishStream(placeholder, placeholder.content, null, true);
    }

    private void stopStreaming(boolean silent) {
        if (!streaming) return;
        QaApi.StreamHandle handle = streamHandle;
        streaming = false;
        streamHandle = null;
        streamingMessage = null;
        if (handle != null) {
            try {
                handle.abort();
            } catch (Exception ignored) {
            }
        }
        if (!current.messages.isEmpty()) {
            QaApi.Message last = current.messages.get(current.messages.size() - 1);
            if ("assistant".equals(last.role) && last.streaming) {
                last.streaming = false;
                last.suggestions = new ArrayList<>();
                last.statusLabel = null;
                if (last.content.trim().isEmpty()) {
                    current.messages.remove(last);
                } else {
                    last.stopped = true;
                }
            }
        }
        current.updatedAt = System.currentTimeMillis();
        setComposerStreaming(false);
        renderChat();
        refreshSessions();
        if (!silent) showToast("已停止生成");
        updateSendState();
    }

    // ===================== Drawer =====================
    private void buildDrawer() {
        drawerRoot = new FrameLayout(this);
        drawerRoot.setVisibility(View.GONE);
        root.addView(drawerRoot, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        drawerScrim = new View(this);
        drawerScrim.setBackgroundColor(0x78081828);
        drawerScrim.setOnClickListener(v -> closeDrawer());
        drawerRoot.addView(drawerScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setBackgroundColor(0xFFF5F8FB);
        drawerPanel.setElevation(dp(12));
        int panelWidth = Math.min(Math.round(getResources().getDisplayMetrics().widthPixels * 0.86f), dp(370));
        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                panelWidth, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
        drawerRoot.addView(drawerPanel, panelLp);

        // Drawer header
        LinearLayout drawerHeader = new LinearLayout(this);
        drawerHeader.setOrientation(LinearLayout.HORIZONTAL);
        drawerHeader.setGravity(Gravity.CENTER_VERTICAL);
        drawerHeader.setBackgroundColor(Color.WHITE);
        drawerHeader.setPadding(dp(15), dp(16), dp(15), dp(14));
        drawerHeaderView = drawerHeader;

        FrameLayout drawerMark = new FrameLayout(this);
        GradientDrawable dmBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{NAVY, BRAND});
        dmBg.setCornerRadius(dp(12));
        drawerMark.setBackground(dmBg);
        drawerMark.setElevation(dp(2));
        drawerMark.addView(iconView(R.drawable.ic_sparkle, 0xFFFFFFFF, 19f),
                new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));
        drawerHeader.addView(drawerMark, new LinearLayout.LayoutParams(dp(38), dp(38)));
        drawerHeader.addView(hSpace(dp(10)));

        LinearLayout drawerCopy = new LinearLayout(this);
        drawerCopy.setOrientation(LinearLayout.VERTICAL);
        TextView drawerTitle = textView("员工智能助手", 13.6f, INK, true);
        drawerTitle.setSingleLine(true);
        drawerTitle.setEllipsize(TextUtils.TruncateAt.END);
        drawerCopy.addView(drawerTitle);
        LinearLayout drawerStatusRow = new LinearLayout(this);
        drawerStatusRow.setOrientation(LinearLayout.HORIZONTAL);
        drawerStatusRow.setGravity(Gravity.CENTER_VERTICAL);
        View onlineDot = new View(this);
        onlineDot.setBackground(oval(0xFF55D7B1));
        drawerStatusRow.addView(onlineDot, new LinearLayout.LayoutParams(dp(4), dp(4)));
        drawerStatusRow.addView(hSpace(dp(4)));
        drawerStatusRow.addView(textView("企业知识库 · 在线", 7.4f, INK3, false));
        LinearLayout.LayoutParams dsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dsLp.topMargin = dp(2);
        drawerCopy.addView(drawerStatusRow, dsLp);
        drawerHeader.addView(drawerCopy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        drawerHeader.addView(hSpace(dp(10)));

        FrameLayout closeBtn = new FrameLayout(this);
        setRipple(closeBtn, oval(0xFFF1F5F9), 0x22000000);
        closeBtn.setContentDescription("关闭菜单");
        closeBtn.addView(iconView(R.drawable.ic_close, INK2, 16f),
                new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
        closeBtn.setOnClickListener(v -> closeDrawer());
        drawerHeader.addView(closeBtn, new LinearLayout.LayoutParams(dp(30), dp(30)));
        drawerPanel.addView(drawerHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Toolbar
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.VERTICAL);
        toolbar.setBackgroundColor(Color.WHITE);
        toolbar.setPadding(dp(14), dp(2), dp(14), dp(13));
        LinearLayout newChat = new LinearLayout(this);
        newChat.setOrientation(LinearLayout.HORIZONTAL);
        newChat.setGravity(Gravity.CENTER);
        newChat.setMinimumHeight(dp(43));
        newChat.setBackground(roundRectStroke(0xFFF4F7FA, 11, 0xFFE5EDF4, 1));
        newChat.addView(iconView(R.drawable.ic_plus, BRAND, 16f));
        newChat.addView(hSpace(dp(6)));
        newChat.addView(textView("新建会话", 9.7f, INK, true));
        newChat.setClickable(true);
        newChat.setOnClickListener(v -> startNewChat());
        toolbar.addView(newChat, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(43)));
        drawerPanel.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // History section head
        LinearLayout sectionHead = new LinearLayout(this);
        sectionHead.setOrientation(LinearLayout.HORIZONTAL);
        sectionHead.setGravity(Gravity.CENTER_VERTICAL);
        sectionHead.setPadding(dp(16), dp(13), dp(16), dp(8));
        LinearLayout sectionTitle = new LinearLayout(this);
        sectionTitle.setOrientation(LinearLayout.HORIZONTAL);
        sectionTitle.setGravity(Gravity.CENTER_VERTICAL);
        sectionTitle.addView(textView("历史会话", 9.3f, INK, true));
        sectionTitle.addView(hSpace(dp(6)));
        historyCountBadge = textView("0", 7f, BRAND, true);
        historyCountBadge.setGravity(Gravity.CENTER);
        historyCountBadge.setMinWidth(dp(17));
        historyCountBadge.setPadding(dp(5), 0, dp(5), 0);
        historyCountBadge.setBackground(roundRect(0xFFE8EFF6, 8));
        historyCountBadge.setIncludeFontPadding(false);
        sectionTitle.addView(historyCountBadge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(16)));
        sectionHead.addView(sectionTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        drawerPanel.addView(sectionHead, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Session list
        sessionScroll = new ScrollView(this);
        sessionScroll.setVerticalScrollBarEnabled(false);
        sessionListContainer = new LinearLayout(this);
        sessionListContainer.setOrientation(LinearLayout.VERTICAL);
        sessionListContainer.setPadding(dp(12), dp(2), dp(12), dp(16));
        sessionScroll.addView(sessionListContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        drawerPanel.addView(sessionScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Footer
        TextView footer = textView("会话记录由智能问答服务统一管理。", 6.6f, 0xFFA4AFBD, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(16), dp(10), dp(16), dp(14));
        footer.setBackgroundColor(0xFFF5F8FB);
        drawerFooter = footer;
        drawerPanel.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void openDrawer() {
        renderHistory();
        drawerOpen = true;
        drawerRoot.setVisibility(View.VISIBLE);
        drawerRoot.setAlpha(0f);
        drawerRoot.animate().alpha(1f).setDuration(200).start();
        int startX = drawerPanel.getWidth() > 0 ? -drawerPanel.getWidth() : -dp(340);
        drawerPanel.setTranslationX(startX);
        drawerPanel.animate().translationX(0f).setDuration(240).start();
        refreshSessions();
    }

    private void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;
        drawerPanel.animate().translationX(-drawerPanel.getWidth()).setDuration(200)
                .withEndAction(() -> {
                    if (!drawerOpen) drawerRoot.setVisibility(View.GONE);
                }).start();
        drawerRoot.animate().alpha(0f).setDuration(200).start();
    }

    private void renderHistory() {
        List<QaApi.SessionSummary> sorted = new ArrayList<>(sessions);
        Collections.sort(sorted, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        updateHistoryBadge();
        sessionListContainer.removeAllViews();

        if (sorted.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(dp(24), dp(140), dp(24), dp(24));
            FrameLayout emptyIcon = new FrameLayout(this);
            emptyIcon.setBackground(roundRect(0xFFEAF1F7, 16));
            emptyIcon.addView(iconView(R.drawable.ic_chat_bubble, 0xFF7890A6, 24f),
                    new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
            empty.addView(emptyIcon, new LinearLayout.LayoutParams(dp(52), dp(52)));
            LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hLp.topMargin = dp(14);
            empty.addView(textView("还没有会话记录", 10f, INK, true), hLp);
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pLp.topMargin = dp(5);
            TextView hint = textView("开始一次新的对话，\n它会自动保存在这里。", 7.7f, INK3, false);
            hint.setGravity(Gravity.CENTER);
            empty.addView(hint, pLp);
            sessionListContainer.addView(empty);
            return;
        }

        for (QaApi.SessionSummary session : sorted) {
            boolean isCurrent = session.id.equals(current.id) && !current.messages.isEmpty();
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.TOP);
            item.setPadding(dp(11), dp(12), dp(11), dp(12));
            GradientDrawable bg = isCurrent
                    ? roundRectStroke(0xFFFBFDFE, 13, 0x520B5B84, 1)
                    : roundRectStroke(Color.WHITE, 13, 0xFFE6ECF3, 1);
            item.setBackground(bg);
            item.setElevation(dp(1));
            LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            itemLp.bottomMargin = dp(9);
            item.setClickable(true);
            item.setOnClickListener(v -> openSession(session.id));

            FrameLayout iconBox = new FrameLayout(this);
            iconBox.setBackground(roundRect(0xFFEDF5FA, 9));
            iconBox.addView(iconView(R.drawable.ic_chat_bubble, BRAND, 15f),
                    new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
            item.addView(iconBox, new LinearLayout.LayoutParams(dp(30), dp(30)));
            item.addView(hSpace(dp(10)));

            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setMinimumWidth(0);

            LinearLayout topline = new LinearLayout(this);
            topline.setOrientation(LinearLayout.HORIZONTAL);
            topline.setGravity(Gravity.CENTER_VERTICAL);
            TextView title = textView(session.title == null ? "历史会话" : session.title, 9.3f, INK, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            topline.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (isCurrent) {
                topline.addView(hSpace(dp(5)));
                TextView currentTag = textView("当前", 6.2f, BRAND, false);
                currentTag.setPadding(dp(4), dp(2), dp(4), dp(2));
                currentTag.setBackground(roundRect(BLUE_SOFT, 4));
                topline.addView(currentTag);
            }
            content.addView(topline);

            LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            previewLp.topMargin = dp(4);
            TextView preview = textView(session.preview == null ? "暂无对话内容" : session.preview, 7.7f, INK2, false);
            preview.setMaxLines(2);
            preview.setEllipsize(TextUtils.TruncateAt.END);
            preview.setLineSpacing(dp(1), 1.1f);
            content.addView(preview, previewLp);

            LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            metaLp.topMargin = dp(6);
            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.HORIZONTAL);
            meta.setGravity(Gravity.CENTER_VERTICAL);
            meta.addView(textView(formatRelative(session.updatedAt), 6.6f, INK3, false));
            meta.addView(hSpace(dp(5)));
            View metaDot = new View(this);
            metaDot.setBackground(oval(0xFFB6C2D0));
            meta.addView(metaDot, new LinearLayout.LayoutParams(dp(2), dp(2)));
            meta.addView(hSpace(dp(5)));
            int turns = Math.max(1, session.turns);
            meta.addView(textView(turns + " 轮对话", 6.6f, INK3, false));
            content.addView(meta, metaLp);

            item.addView(content, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            sessionListContainer.addView(item, itemLp);
        }
    }

    private void updateHistoryBadge() {
        int count = sessions.size();
        if (historyDot != null) historyDot.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        if (welcomeHistoryCount != null) welcomeHistoryCount.setText(String.valueOf(count));
        if (historyCountBadge != null) historyCountBadge.setText(String.valueOf(count));
    }

    // ===================== Sessions =====================
    private void refreshSessions() {
        QaApi.listSessions(new QaApi.Callback<List<QaApi.SessionSummary>>() {
            @Override
            public void onSuccess(List<QaApi.SessionSummary> list) {
                sessions.clear();
                if (list != null) sessions.addAll(list);
                updateHistoryBadge();
                if (drawerOpen) renderHistory();
            }

            @Override
            public void onError(Exception error) {
                // 列表查询失败时保留上一次结果，不打断当前对话。
            }
        });
    }

    private void startNewChat() {
        if (streaming) stopStreaming(true);
        input.setText("");
        current = blankSession();
        streamingMessage = null;
        setComposerStreaming(false);
        renderChat();
        closeDrawer();
        QaApi.createSession(new QaApi.Callback<QaApi.SessionDetail>() {
            @Override
            public void onSuccess(QaApi.SessionDetail detail) {
                if (current.id.isEmpty() && current.messages.isEmpty() && detail != null) {
                    current.id = detail.id;
                    current.title = detail.title == null ? "新会话" : detail.title;
                    current.createdAt = detail.createdAt;
                    current.updatedAt = detail.updatedAt;
                }
                refreshSessions();
            }

            @Override
            public void onError(Exception error) {
                refreshSessions();
            }
        });
        showToast("已新建会话");
    }

    private void openSession(String sessionId) {
        if (streaming) stopStreaming(true);
        if (openingSession) return;
        openingSession = true;
        QaApi.getSessionDetail(sessionId, new QaApi.Callback<QaApi.SessionDetail>() {
            @Override
            public void onSuccess(QaApi.SessionDetail detail) {
                openingSession = false;
                QaApi.SessionDetail next = new QaApi.SessionDetail();
                next.id = detail.id == null || detail.id.isEmpty() ? sessionId : detail.id;
                next.title = detail.title == null ? "历史会话" : detail.title;
                next.createdAt = detail.createdAt;
                next.updatedAt = detail.updatedAt;
                next.messages = new ArrayList<>(detail.messages);
                current = next;
                closeDrawer();
                renderChat();
                renderHistory();
                mainHandler.postDelayed(() -> scrollToBottom(true), 30);
            }

            @Override
            public void onError(Exception error) {
                openingSession = false;
                showToast("会话详情加载失败");
            }
        });
    }

    // ===================== Helpers =====================
    private void buildToast() {
        toastView = textView("", 8.5f, Color.WHITE, false);
        toastView.setGravity(Gravity.CENTER);
        toastView.setPadding(dp(13), dp(9), dp(13), dp(9));
        toastView.setBackground(roundRect(0xEB0F2335, 10));
        toastView.setElevation(dp(8));
        toastView.setVisibility(View.GONE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = dp(104);
        root.addView(toastView, lp);
    }

    private void showToast(String message) {
        if (toastView == null) return;
        if (toastHideTask != null) mainHandler.removeCallbacks(toastHideTask);
        toastView.setText(message);
        toastView.setVisibility(View.VISIBLE);
        toastView.setAlpha(0f);
        toastView.setTranslationY(dp(7));
        toastView.animate().alpha(1f).translationY(0f).setDuration(180).start();
        toastHideTask = () -> toastView.animate().alpha(0f).translationY(dp(7)).setDuration(180)
                .withEndAction(() -> toastView.setVisibility(View.GONE)).start();
        mainHandler.postDelayed(toastHideTask, 1900);
    }

    private void scrollToBottom(boolean force) {
        if (chatScroll == null) return;
        mainHandler.post(() -> {
            if (force) {
                chatScroll.fullScroll(View.FOCUS_DOWN);
            } else {
                View last = messagesContainer.getChildCount() > 0
                        ? messagesContainer.getChildAt(messagesContainer.getChildCount() - 1)
                        : null;
                if (last != null) chatScroll.smoothScrollTo(0, chatScroll.getScrollY());
            }
        });
    }

    private boolean isNearBottom() {
        if (chatScroll == null) return true;
        View child = chatScroll.getChildAt(0);
        if (child == null) return true;
        int distance = child.getBottom() - (chatScroll.getScrollY() + chatScroll.getHeight());
        return distance < dp(120);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && input != null) {
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
    }

    private void copyAssistantMessage(int index) {
        if (index < 0 || index >= current.messages.size()) return;
        QaApi.Message message = current.messages.get(index);
        if (!"assistant".equals(message.role)) return;
        String text = message.content == null ? "" : message.content.trim();
        if (text.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("员工智能助手回答", text));
            showToast("回答已复制");
        }
    }

    private static String titleFromPrompt(String prompt) {
        String clean = prompt == null ? "" : prompt.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) return "新会话";
        return clean.length() <= 18 ? clean : clean.substring(0, 18) + "…";
    }

    private static String twoDigits(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    private static String formatClock(long timestamp) {
        if (timestamp <= 0) return "";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(timestamp);
        return twoDigits(c.get(Calendar.HOUR_OF_DAY)) + ":" + twoDigits(c.get(Calendar.MINUTE));
    }

    private static boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private static String formatSessionDate(long timestamp) {
        if (timestamp <= 0) return "刚刚";
        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(timestamp);
        Calendar today = Calendar.getInstance();
        if (isSameDay(date, today)) return "今天 " + formatClock(timestamp);
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (isSameDay(date, yesterday)) return "昨天 " + formatClock(timestamp);
        if (date.get(Calendar.YEAR) == today.get(Calendar.YEAR)) {
            return (date.get(Calendar.MONTH) + 1) + "月" + date.get(Calendar.DAY_OF_MONTH) + "日 " + formatClock(timestamp);
        }
        return date.get(Calendar.YEAR) + "年" + (date.get(Calendar.MONTH) + 1) + "月" + date.get(Calendar.DAY_OF_MONTH) + "日";
    }

    private static String formatRelative(long timestamp) {
        if (timestamp <= 0) return "刚刚";
        long diff = Math.max(0, System.currentTimeMillis() - timestamp);
        long minute = 60 * 1000L;
        long hour = 60 * minute;
        long day = 24 * hour;
        if (diff < minute) return "刚刚";
        if (diff < hour) return (diff / minute) + " 分钟前";
        if (diff < day) return (diff / hour) + " 小时前";
        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(timestamp);
        Calendar today = Calendar.getInstance();
        if (isSameDay(date, today)) return "今天";
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (isSameDay(date, yesterday)) return "昨天";
        return (date.get(Calendar.MONTH) + 1) + "月" + date.get(Calendar.DAY_OF_MONTH) + "日";
    }
}
