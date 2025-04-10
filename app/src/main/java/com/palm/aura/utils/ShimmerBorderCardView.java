package com.palm.aura.utils;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.animation.LinearInterpolator;

import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.palm.aura.R;

public class ShimmerBorderCardView extends MaterialCardView {
    private boolean isShimmerActive = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private SweepGradient sweepGradient;
    private final Matrix rotateMatrix = new Matrix();
    private float rotationAngle = 0f;
    private ValueAnimator animator;

    private final int borderWidth = 8; // adjust to fit your design

    int shimmerMid = ContextCompat.getColor(getContext(), R.color.primary);
    private final int[] shimmerColors = new int[]{
            Color.TRANSPARENT,
            shimmerMid,
            Color.TRANSPARENT
    };

    public ShimmerBorderCardView(Context context) {
        super(context);
        init();
    }

    public ShimmerBorderCardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ShimmerBorderCardView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setWillNotDraw(false);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(borderWidth);
    }

    private void createGradient(int width, int height) {
        float centerX = width / 2f;
        float centerY = height / 2f;
        sweepGradient = new SweepGradient(centerX, centerY, shimmerColors, null);
        paint.setShader(sweepGradient);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (!isShimmerActive) return;

        int width = getWidth();
        int height = getHeight();

        if (sweepGradient == null) {
            createGradient(width, height);
        }

        rotateMatrix.setRotate(rotationAngle, width / 2f, height / 2f);
        sweepGradient.setLocalMatrix(rotateMatrix);

        float radius = getRadius();
        RectF rect = new RectF(
                borderWidth / 2f,
                borderWidth / 2f,
                width - borderWidth / 2f,
                height - borderWidth / 2f
        );

        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    public void startShimmer() {
        if (animator != null && animator.isRunning()) return;

        this.isShimmerActive = true;
        animator = ValueAnimator.ofFloat(0f, 360f);
        animator.setDuration(2000);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(animation -> {
            rotationAngle = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
        invalidate(); // force redraw to show the border immediately
    }

    public void stopShimmer() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        this.isShimmerActive = false;
        rotationAngle = 0f;
        invalidate(); // force redraw to hide the border
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopShimmer();
    }

    public boolean isShimmerActive() {
        return isShimmerActive;
    }

    public void setShimmerActive(boolean shimmerActive) {
        isShimmerActive = shimmerActive;
    }
}

