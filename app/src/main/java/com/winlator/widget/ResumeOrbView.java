package com.winlator.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

public class ResumeOrbView extends View {
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ringRect = new RectF();
    private float glintAngle = 0f;
    private float ringProgress = 0f;
    private ValueAnimator glintAnimator;
    private RadialGradient haloGradient;
    private SweepGradient glintGradient;

    public ResumeOrbView(Context context) {
        this(context, null);
    }

    public ResumeOrbView(Context context, AttributeSet attrs) {
        super(context, attrs);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setColor(Color.WHITE);
    }

    public void setRingProgress(float ringProgress) {
        this.ringProgress = Math.min(1f, Math.max(0f, ringProgress));
        invalidate();
    }

    public void startGlint() {
        stopGlint();
        glintAnimator = ValueAnimator.ofFloat(0f, 360f);
        glintAnimator.setDuration(3600);
        glintAnimator.setRepeatCount(ValueAnimator.INFINITE);
        glintAnimator.setInterpolator(new LinearInterpolator());
        glintAnimator.addUpdateListener((animator) -> {
            glintAngle = (float)animator.getAnimatedValue();
            invalidate();
        });
        glintAnimator.start();
    }

    public void stopGlint() {
        if (glintAnimator != null) {
            glintAnimator.cancel();
            glintAnimator = null;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float centerX = w / 2f;
        float centerY = h / 2f;
        float haloRadius = Math.min(w, h) * 0.8f;
        haloGradient = new RadialGradient(centerX, centerY, haloRadius,
            new int[]{Color.argb(89, 0, 0, 0), Color.argb(89, 0, 0, 0), Color.TRANSPARENT},
            new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP);
        glintGradient = new SweepGradient(centerX, centerY,
            new int[]{Color.TRANSPARENT, Color.argb(102, 255, 255, 255), Color.TRANSPARENT, Color.TRANSPARENT},
            new float[]{0f, 0.083f, 0.166f, 1f});
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(cx, cy);
        float density = getResources().getDisplayMetrics().density;
        float stroke = 2.5f * density;

        if (haloGradient != null) {
            fillPaint.setShader(haloGradient);
            fillPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, radius * 0.8f, fillPaint);
            fillPaint.setShader(null);
        }

        fillPaint.setColor(0x14FFFFFF);
        canvas.drawCircle(cx, cy, radius, fillPaint);

        float ringRadius = radius * 0.92f;
        ringRect.set(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius);

        if (glintGradient != null) {
            canvas.save();
            canvas.rotate(glintAngle, cx, cy);
            strokePaint.setShader(glintGradient);
            strokePaint.setStrokeWidth(stroke);
            canvas.drawArc(ringRect, 0f, 360f, false, strokePaint);
            strokePaint.setShader(null);
            canvas.restore();
        }

        if (ringProgress > 0f) {
            strokePaint.setStrokeWidth(stroke);
            canvas.drawArc(ringRect, -90f, 360f * ringProgress, false, strokePaint);
        }
    }
}