package com.deskpod.core.main;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Dotted ring that turns once every 1.4 seconds (the boot spinner in the mockup).
 * The animation stays still when the phone has animations turned off.
 */
public class DpSpinnerView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animator;

    public DpSpinnerView(Context context) {
        super(context);
        init();
    }

    public DpSpinnerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0xFFF4F5FF);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        boolean animate = true;
        try {
            animate = Settings.Global.getFloat(getContext().getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
        } catch (Exception ignored) {
        }
        if (animate) {
            animator = ValueAnimator.ofFloat(0f, 360f);
            animator.setDuration(1400);
            animator.setInterpolator(new LinearInterpolator());
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    setRotation((Float) a.getAnimatedValue());
                }
            });
            animator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        float u = size / 32f; // the mockup spinner is drawn in a 32 x 32 box
        paint.setStrokeWidth(3 * u);
        // stroke-dasharray "3 8" on a circle of radius 12
        paint.setPathEffect(new DashPathEffect(new float[]{3 * u, 8 * u}, 0));
        canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, 12 * u, paint);
    }
}
