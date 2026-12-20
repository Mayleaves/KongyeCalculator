package com.kongye.calculator;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;

/** Draw the icon on the first native frame while the calculator loads underneath. */
final class BrandSplashView extends View {
    private static final int SPLASH_MS = 1250;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path leaf = new Path();
    private final Path visible = new Path();
    private final PathMeasure outline, vein;
    private final float iconSize, titleGap;
    private final boolean animationsEnabled = ValueAnimator.areAnimatorsEnabled();
    private final int background, ink, border, tile, tileBorder, accent, onAccent;
    private final Runnable initializePage, onFinished;
    private long started;
    private boolean pageReady, skipped, finished;

    BrandSplashView(Context context, boolean dark, Runnable initializePage, Runnable onFinished) {
        super(context);
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        iconSize = 124f * metrics.density;
        titleGap = 14f * metrics.density;
        background = Color.parseColor(dark ? "#1C1F27" : "#FFFFFF");
        ink = Color.parseColor(dark ? "#ECEEF4" : "#22252A");
        border = Color.parseColor(dark ? "#343949" : "#CFD3DC");
        tile = Color.parseColor(dark ? "#262A36" : "#F1F3F7");
        tileBorder = Color.parseColor(dark ? "#383E50" : "#DCE0E8");
        accent = Color.parseColor(dark ? "#FFFFFF" : "#22252A");
        onAccent = Color.parseColor(dark ? "#15171E" : "#FFFFFF");
        this.initializePage = initializePage;
        this.onFinished = onFinished;

        titlePaint.setColor(ink);
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titlePaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 22, metrics));
        titlePaint.setLetterSpacing(.08f);

        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        leaf.moveTo(158, 98);
        leaf.cubicTo(118, 98, 98, 118, 98, 158);
        leaf.cubicTo(138, 158, 158, 138, 158, 98);
        leaf.close();
        outline = new PathMeasure(leaf, false);
        Path stem = new Path();
        stem.moveTo(107, 149);
        stem.lineTo(147, 109);
        vein = new PathMeasure(stem, false);

        setBackgroundColor(background);
        setContentDescription("空叶计算器启动动画，点按可跳过");
        setOnClickListener(view -> {
            skipped = true;
            finishWhenReady();
        });
    }

    void pageReady() {
        pageReady = true;
        finishWhenReady();
    }

    private void finishWhenReady() {
        if (finished || !pageReady) return;
        if (!skipped && animationsEnabled && SystemClock.uptimeMillis() - started < SPLASH_MS) return;
        finished = true;
        animate().alpha(0f).setDuration(animationsEnabled ? 160 : 0).withEndAction(onFinished).start();
    }

    private float progress(long elapsed, int delay, int duration) {
        float value = Math.max(0f, Math.min(1f, (elapsed - delay) / (float) duration));
        return 1f - (1f - value) * (1f - value);
    }

    private void style(int color, float stroke) {
        paint.setColor(color);
        paint.setStyle(stroke > 0 ? Paint.Style.STROKE : Paint.Style.FILL);
        paint.setStrokeWidth(stroke);
    }

    private void tile(Canvas canvas, float x, float y) {
        style(tile, 0);
        canvas.drawRoundRect(x, y, x + 80, y + 80, 20, 20, paint);
        style(tileBorder, 2);
        canvas.drawRoundRect(x, y, x + 80, y + 80, 20, 20, paint);
    }

    private void segment(Canvas canvas, PathMeasure path, float progress, int color, float width) {
        visible.rewind();
        path.getSegment(0, path.getLength() * progress, visible, true);
        style(color, width);
        canvas.drawPath(visible, paint);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = SystemClock.uptimeMillis();
        if (started == 0) {
            started = now;
            postDelayed(initializePage, 32);
        }
        long elapsed = animationsEnabled && !skipped ? now - started : SPLASH_MS;
        float centerX = getWidth() / 2f;
        float titleHeight = titlePaint.getTextSize() * 1.4f;
        float top = (getHeight() - iconSize - titleGap - titleHeight) / 2f;
        canvas.save();
        canvas.translate(centerX, top + iconSize / 2f);
        canvas.scale(iconSize / 256f, iconSize / 256f);
        canvas.translate(-128, -128);

        style(border, 3);
        canvas.drawRoundRect(8, 8, 248, 248, 56, 56, paint);
        tile(canvas, 42, 42);
        tile(canvas, 134, 42);
        tile(canvas, 42, 134);
        style(ink, 6);
        canvas.drawLine(67, 80, 93, 80, paint);
        canvas.drawLine(80, 67, 80, 93, paint);
        canvas.drawLine(162, 80, 188, 80, paint);
        canvas.drawLine(67, 174, 93, 174, paint);
        style(ink, 0);
        canvas.drawCircle(175, 68, 3.4f, paint);
        canvas.drawCircle(175, 92, 3.4f, paint);
        style(accent, 0);
        canvas.drawRoundRect(134, 134, 214, 214, 20, 20, paint);
        style(onAccent, 6.5f);
        canvas.drawLine(161, 167, 191, 167, paint);
        canvas.drawLine(161, 181, 191, 181, paint);

        style(background, 0);
        canvas.drawPath(leaf, paint);
        segment(canvas, outline, progress(elapsed, 160, 740), ink, 5.5f);
        segment(canvas, vein, progress(elapsed, 530, 480), accent, 4.5f);
        canvas.restore();

        float titleY = top + iconSize + titleGap + titleHeight / 2f;
        float baseline = titleY - (titlePaint.ascent() + titlePaint.descent()) / 2f;
        canvas.drawText("空叶计算器", centerX, baseline, titlePaint);

        finishWhenReady();
        if (!finished && elapsed < SPLASH_MS) postInvalidateOnAnimation();
    }
}
