package com.qwibbler.salarm.salah;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class QiblaGridOverlayView extends View {

    private final Paint mMajorLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mMinorLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mClipPath = new Path();

    public QiblaGridOverlayView(Context context) {
        super(context);
        init();
    }

    public QiblaGridOverlayView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public QiblaGridOverlayView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setClickable(false);
        setFocusable(false);

        mMajorLinePaint.setStyle(Paint.Style.STROKE);
        mMajorLinePaint.setStrokeWidth(dpToPx(0.75f));
        mMajorLinePaint.setColor(Color.argb((int) (255 * 0.75f), 0, 0, 0));

        mMinorLinePaint.setStyle(Paint.Style.STROKE);
        mMinorLinePaint.setStrokeWidth(dpToPx(0.5f));
        mMinorLinePaint.setColor(Color.argb((int) (255 * 0.5f), 0, 0, 0));
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent event) {
        return false;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float cx = width / 2f;
        float cy = height / 2f;
        float radius = Math.min(width, height) / 2f;

        canvas.save();
        mClipPath.reset();
        mClipPath.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(mClipPath);

        float step = dpToPx(40f);
        for (float offset = step; offset < radius; offset += step) {
            canvas.drawLine(cx - offset, 0, cx - offset, height, mMinorLinePaint);
            canvas.drawLine(cx + offset, 0, cx + offset, height, mMinorLinePaint);

            canvas.drawLine(0, cy - offset, width, cy - offset, mMinorLinePaint);
            canvas.drawLine(0, cy + offset, width, cy + offset, mMinorLinePaint);
        }

        canvas.drawLine(cx, 0, cx, height, mMajorLinePaint);
        canvas.drawLine(0, cy, width, cy, mMajorLinePaint);

        canvas.restore();
    }
}
