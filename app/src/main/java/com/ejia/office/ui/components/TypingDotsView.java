package com.ejia.office.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** 三点跳动加载指示器，对应 H5 的 .typing 动画。 */
public class TypingDotsView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dotSize;
    private final float gap;
    private ValueAnimator animator;
    private float phase;

    public TypingDotsView(Context context) {
        super(context);
        float density = context.getResources().getDisplayMetrics().density;
        dotSize = 5 * density;
        gap = 4 * density;
        paint.setColor(Color.parseColor("#7DA8BF"));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = Math.round(dotSize * 3 + gap * 2);
        int height = Math.round(dotSize * 2);
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float radius = dotSize / 2f;
        float baseY = getHeight() / 2f;
        float bounce = dotSize * 0.6f;
        for (int i = 0; i < 3; i++) {
            float local = (phase - i * 0.14f) % 1f;
            if (local < 0) local += 1f;
            float offset;
            float alpha;
            if (local < 0.3f) {
                float t = local / 0.3f;
                offset = -bounce * (float) Math.sin(t * Math.PI);
                alpha = 0.42f + 0.58f * t;
            } else if (local < 0.6f) {
                float t = (local - 0.3f) / 0.3f;
                offset = -bounce * (float) Math.sin((1 - t) * Math.PI);
                alpha = 1f - 0.58f * t;
            } else {
                offset = 0;
                alpha = 0.42f;
            }
            paint.setAlpha(Math.round(255 * alpha));
            float cx = radius + i * (dotSize + gap);
            canvas.drawCircle(cx, baseY + offset, radius, paint);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    private void start() {
        if (animator != null && animator.isRunning()) return;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1050);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (Float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    private void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }
}
