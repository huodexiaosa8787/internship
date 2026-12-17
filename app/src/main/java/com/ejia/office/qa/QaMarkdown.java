package com.ejia.office.qa;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 轻量 Markdown 渲染，对应 H5 app.js 中的 renderMarkdown：
 * 支持 #### / ### 标题、- / • 无序列表、1. 有序列表、--- 分隔线、**加粗**、`代码`。
 */
public final class QaMarkdown {
    private QaMarkdown() {}

    private static final Pattern INLINE = Pattern.compile("\\*\\*(.+?)\\*\\*|`([^`]+)`");

    public static CharSequence render(String raw) {
        String source = raw == null ? "" : raw.replace("\r\n", "\n");
        String[] lines = source.split("\n", -1);
        SpannableStringBuilder out = new SpannableStringBuilder();
        boolean pendingBreak = false;

        for (String original : lines) {
            String line = original.trim();
            if (line.isEmpty()) {
                pendingBreak = out.length() > 0;
                continue;
            }
            if (pendingBreak) {
                out.append("\n\n");
                pendingBreak = false;
            } else if (out.length() > 0) {
                out.append("\n");
            }
            int start = out.length();

            if (line.startsWith("#### ") || line.startsWith("### ")) {
                String text = line.startsWith("#### ") ? line.substring(5) : line.substring(4);
                appendInline(out, text);
                int end = out.length();
                out.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(Color.parseColor("#152238")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(1.05f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }
            if ("---".equals(line)) {
                out.append("────────────");
                out.setSpan(new ForegroundColorSpan(Color.parseColor("#DFE7F0")), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }
            if (line.startsWith("- ") || line.startsWith("• ")) {
                out.append("• ");
                out.setSpan(new ForegroundColorSpan(Color.parseColor("#7DA8BF")), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendInline(out, line.substring(2));
                continue;
            }
            Matcher ordered = Pattern.compile("^(\\d+)[.、]\\s+(.*)$").matcher(line);
            if (ordered.matches()) {
                out.append(ordered.group(1)).append(".  ");
                out.setSpan(new ForegroundColorSpan(Color.parseColor("#0B5B84")), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendInline(out, ordered.group(2));
                continue;
            }
            appendInline(out, line);
        }
        return out;
    }

    private static void appendInline(SpannableStringBuilder out, String text) {
        Matcher matcher = INLINE.matcher(text);
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                out.append(text, last, matcher.start());
            }
            int segStart = out.length();
            if (matcher.group(1) != null) {
                out.append(matcher.group(1));
                int segEnd = out.length();
                out.setSpan(new StyleSpan(Typeface.BOLD), segStart, segEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(Color.parseColor("#0C3F5D")), segStart, segEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                out.append(matcher.group(2));
                int segEnd = out.length();
                out.setSpan(new TypefaceSpan("monospace"), segStart, segEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new BackgroundColorSpan(Color.parseColor("#F2F5F9")), segStart, segEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(Color.parseColor("#243247")), segStart, segEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            last = matcher.end();
        }
        if (last < text.length()) {
            out.append(text, last, text.length());
        }
    }
}
