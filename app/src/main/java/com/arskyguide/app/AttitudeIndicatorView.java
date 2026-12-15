package com.arskyguide.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/** Compact virtual-horizon indicator used by the sensor simulator. */
public final class AttitudeIndicatorView extends View {
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint devicePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path horizon = new Path();
    private double azimuth = 142.4;
    private double pitch = 34.8;
    private double roll = -2.1;

    public AttitudeIndicatorView(Context context, AttributeSet attrs) {
        super(context, attrs);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2f);
        linePaint.setColor(0xCC69E7FF);
        textPaint.setColor(0xBFFFFFFF);
        textPaint.setTextSize(11f * getResources().getDisplayMetrics().scaledDensity);
        devicePaint.setStyle(Paint.Style.STROKE);
        devicePaint.setStrokeWidth(2f);
        devicePaint.setColor(0xFFFFFFFF);
    }

    public void setAttitude(double azimuth, double pitch, double roll) {
        this.azimuth = azimuth;
        this.pitch = pitch;
        this.roll = roll;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) * 0.36f;

        linePaint.setStyle(Paint.Style.STROKE);
        canvas.drawCircle(cx, cy, radius, linePaint);
        canvas.drawCircle(cx, cy, radius * 0.72f, linePaint);
        canvas.drawLine(cx - radius * 1.18f, cy, cx - radius * 0.9f, cy, linePaint);
        canvas.drawLine(cx + radius * 0.9f, cy, cx + radius * 1.18f, cy, linePaint);

        canvas.save();
        canvas.rotate((float) roll, cx, cy);
        float shift = (float) (pitch / 90.0 * radius * 0.55);
        horizon.reset();
        horizon.moveTo(cx - radius * 1.05f, cy + shift);
        horizon.lineTo(cx + radius * 1.05f, cy + shift);
        canvas.drawPath(horizon, linePaint);
        for (int i = -4; i <= 4; i++) {
            float x = cx + i * radius * 0.25f;
            float length = i % 2 == 0 ? radius * 0.13f : radius * 0.08f;
            canvas.drawLine(x, cy + shift - length, x, cy + shift + length, linePaint);
        }
        canvas.restore();

        devicePaint.setStyle(Paint.Style.STROKE);
        android.graphics.RectF phone = new android.graphics.RectF(cx - radius * 0.16f,
                cy - radius * 0.3f, cx + radius * 0.16f, cy + radius * 0.3f);
        canvas.drawRoundRect(phone, 6 * density, 6 * density, devicePaint);
        canvas.drawCircle(cx, cy - radius * 0.09f, 2 * density, devicePaint);
        canvas.drawText(String.format(java.util.Locale.US, "AZ %05.1f°", azimuth),
                cx - 43 * density, cy + radius + 20 * density, textPaint);
    }
}
