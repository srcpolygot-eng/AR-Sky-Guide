package com.arskyguide.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Draws labels projected from horizontal coordinates into the camera view. */
public final class SkyOverlayView extends View {
    public interface Listener {
        void onAttitudeChanged(double azimuth, double pitch, double roll);
    }

    private static final float HORIZONTAL_FOV_DEGREES = 58.0f;
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint reticlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<AstronomyMath.SkyObject> objects = new ArrayList<>();
    private Listener listener;
    private double azimuth = 180.0;
    private double pitch = 20.0;
    private double roll = 0.0;
    private double latitude = 0.0;
    private double longitude = 0.0;
    private boolean simulation;
    private float downX;
    private float downY;

    public SkyOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setFocusable(true);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelPaint.setTextSize(15f);
        detailPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        detailPaint.setTextSize(11f);
        markerPaint.setStyle(Paint.Style.STROKE);
        markerPaint.setStrokeWidth(2f);
        reticlePaint.setStyle(Paint.Style.STROKE);
        reticlePaint.setStrokeWidth(1.5f);
        reticlePaint.setColor(0x99FFFFFF);
        cardPaint.setColor(0xB8050B1C);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setAttitude(double azimuth, double pitch, double roll) {
        this.azimuth = AstronomyMath.normalizeAzimuth(azimuth);
        this.pitch = Math.max(-90.0, Math.min(90.0, pitch));
        this.roll = AstronomyMath.normalizeSigned(roll);
        invalidate();
    }

    public void setLocation(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
        refreshCatalog();
    }

    public void setSimulation(boolean simulation) {
        this.simulation = simulation;
        invalidate();
    }

    public void refreshCatalog() {
        objects.clear();
        AstronomyMath.SkyObject[] catalog = AstronomyMath.catalog(latitude, longitude, Instant.now());
        for (AstronomyMath.SkyObject object : catalog) {
            objects.add(object);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawReticle(canvas);
        float density = getResources().getDisplayMetrics().density;
        float horizontalRadians = (float) Math.toRadians(HORIZONTAL_FOV_DEGREES);
        float pixelsPerRadian = getWidth() / (2.0f * (float) Math.tan(horizontalRadians / 2.0f));

        for (AstronomyMath.SkyObject object : objects) {
            double deltaAzimuth = AstronomyMath.angularDifference(object.azimuth, azimuth);
            double deltaAltitude = object.altitude - pitch;
            if (Math.abs(deltaAzimuth) > 42.0 || Math.abs(deltaAltitude) > 35.0) {
                continue;
            }
            float x = getWidth() / 2.0f + (float) Math.toRadians(deltaAzimuth) * pixelsPerRadian;
            float y = getHeight() / 2.0f - (float) Math.toRadians(deltaAltitude) * pixelsPerRadian;
            if (x < -100 || x > getWidth() + 100 || y < -50 || y > getHeight() + 50) {
                continue;
            }
            drawObject(canvas, object, x, y, density);
        }
    }

    private void drawObject(Canvas canvas, AstronomyMath.SkyObject object, float x, float y,
                            float density) {
        float radius = object.type.equals("Star") ? 4.5f * density : 7.0f * density;
        markerPaint.setColor(object.color);
        canvas.drawCircle(x, y, radius, markerPaint);
        canvas.drawLine(x + radius, y, x + radius + 16 * density, y, markerPaint);

        float labelX = x + radius + 22 * density;
        float labelY = y - 3 * density;
        float cardWidth = Math.max(112 * density, labelPaint.measureText(object.name) + 18 * density);
        float cardHeight = 38 * density;
        canvas.drawRoundRect(labelX - 8 * density, labelY - 18 * density,
                labelX + cardWidth, labelY + cardHeight - 18 * density,
                7 * density, 7 * density, cardPaint);
        labelPaint.setColor(object.color);
        canvas.drawText(object.name, labelX, labelY, labelPaint);
        detailPaint.setColor(0xCCFFFFFF);
        canvas.drawText(object.type + " · alt " + Math.round(object.altitude) + "°",
                labelX, labelY + 16 * density, detailPaint);
    }

    private void drawReticle(Canvas canvas) {
        float cx = getWidth() / 2.0f;
        float cy = getHeight() / 2.0f;
        float radius = 18.0f * getResources().getDisplayMetrics().density;
        canvas.drawCircle(cx, cy, radius, reticlePaint);
        canvas.drawLine(cx - radius * 1.5f, cy, cx - radius * 0.6f, cy, reticlePaint);
        canvas.drawLine(cx + radius * 0.6f, cy, cx + radius * 1.5f, cy, reticlePaint);
        canvas.drawLine(cx, cy - radius * 1.5f, cx, cy - radius * 0.6f, reticlePaint);
        canvas.drawLine(cx, cy + radius * 0.6f, cx, cy + radius * 1.5f, reticlePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!simulation) {
            return false;
        }
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_MOVE) {
            float dx = event.getX() - downX;
            float dy = event.getY() - downY;
            float density = getResources().getDisplayMetrics().density;
            azimuth = AstronomyMath.normalizeAzimuth(azimuth + dx * 0.18f / density);
            pitch = Math.max(-30.0, Math.min(85.0, pitch - dy * 0.18f / density));
            roll = AstronomyMath.normalizeSigned(roll + dx * 0.08f / density);
            if (listener != null) {
                listener.onAttitudeChanged(azimuth, pitch, roll);
            }
            invalidate();
            return true;
        }
        return true;
    }
}
