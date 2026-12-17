package com.ejia.office;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.DrawableRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.ejia.office.ui.components.Ui;
import com.ejia.office.ui.home.HomeScreen;
import com.ejia.office.ui.theme.Colors;
import com.google.android.material.snackbar.Snackbar;

public class MainActivity extends AppCompatActivity {
    private static final String[] TAB_LABELS = {"首页", "消息", "工作台", "通讯录", "我的"};
    @DrawableRes
    private static final int[] TAB_ICONS_SELECTED = {
            R.drawable.ic_tab_home_selected, R.drawable.ic_tab_discover_selected,
            R.drawable.ic_tab_workbench_selected, R.drawable.ic_tab_contacts_selected,
            R.drawable.ic_tab_profile_selected
    };
    @DrawableRes
    private static final int[] TAB_ICONS = {
            R.drawable.ic_tab_home, R.drawable.ic_tab_discover,
            R.drawable.ic_tab_workbench, R.drawable.ic_tab_contacts, R.drawable.ic_tab_profile
    };

    private FrameLayout contentHost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                    .setAppearanceLightNavigationBars(true);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Colors.AppBg);

        contentHost = new FrameLayout(this);
        contentHost.setBackgroundColor(Colors.AppBg);
        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        root.addView(contentHost, contentLp);

        LinearLayout bottomBar = Ui.column(this);
        bottomBar.setBackgroundColor(Colors.CardWhite);
        // 拦截底部导航区域的触摸，避免事件穿透到下方首页内容。
        bottomBar.setClickable(true);
        View divider = new View(this);
        divider.setBackgroundColor(Colors.Line);
        bottomBar.addView(divider, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        LinearLayout navBar = Ui.row(this);
        navBar.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        navBar.setGravity(Gravity.CENTER_VERTICAL);
        navBar.setClickable(true);
        bottomBar.addView(navBar, Ui.matchWrap());
        FrameLayout.LayoutParams bottomLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(bottomBar, bottomLp);

        // 仅展示 5 个 Tab 示意，固定选中首页；其他 Tab 不响应点击、不切换页面。
        for (int i = 0; i < TAB_LABELS.length; i++) {
            navBar.addView(buildTabItem(i), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        setContentView(root);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            contentHost.setPadding(0, bars.top, 0, 0);
            bottomBar.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });

        View homePage = new HomeScreen(this).build(onOpenAi, onOpenNativeAi, this::showMessage);
        contentHost.addView(homePage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View buildTabItem(int index) {
        boolean selected = index == 0;
        LinearLayout item = Ui.column(this);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        // 所有 Tab 仅作展示：消费点击事件但不做任何切换或提示。
        item.setClickable(true);
        item.setOnClickListener(v -> {});
        int color = selected ? Colors.Brand : Colors.InkSecondary;
        LinearLayout iconWrap = Ui.column(this);
        iconWrap.setGravity(Gravity.CENTER);
        iconWrap.setMinimumHeight(Ui.dp(this, 30));
        iconWrap.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        if (selected) {
            iconWrap.setBackground(Ui.roundRect(Colors.BrandSoft, Ui.dp(this, 15)));
        }
        int s = Ui.dp(this, 24);
        LinearLayout.LayoutParams iconLp = Ui.lp(s, s);
        iconLp.bottomMargin = Ui.dp(this, 2);
        iconWrap.addView(Ui.icon(this, selected ? TAB_ICONS_SELECTED[index] : TAB_ICONS[index], color, 24f), iconLp);
        item.addView(iconWrap, Ui.wrapWrap());
        android.widget.TextView label = Ui.text(this, TAB_LABELS[index], 9f, color, selected);
        label.setGravity(Gravity.CENTER);
        item.addView(label, Ui.wrapWrap());
        return item;
    }

    private final Runnable onOpenAi = () -> startActivity(new Intent(this, AiQaActivity.class));
    private final Runnable onOpenNativeAi = () -> startActivity(new Intent(this, NativeQaActivity.class));

    private void showMessage(String message) {
        View v = contentHost.getChildCount() > 0 ? contentHost.getChildAt(0) : contentHost;
        Snackbar.make(v, message, Snackbar.LENGTH_SHORT).show();
    }
}
