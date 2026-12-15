package com.arskyguide.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Draws the compass scale, reticle, horizon guide, and projected object labels. */
public final class SkyOverlayView extends View {
    public interface Listener {
        void onAttitudeChanged(double azimuth, double pitch, double roll);
    }

    private static final float HORIZONTAL_FOV_DEGREES = 58.0f;
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint reticlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint compassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<AstronomyMath.SkyObject> objects = new ArrayList<>();
    private final Set<String> visibleObjects = new HashSet<>();
    private Listener listener;
    private double azimuth = 142.4;
    private double pitch = 34.8;
    private double roll = -2.1;
    private double latitude;
    private double longitude;
    private boolean simulation;
    private boolean labelsEnabled = true;
    private boolean starsEnabled = true;
    private boolean planetsEnabled = true;
    private boolean satellitesEnabled = true;
    private int labelDensity = 1;
    private int labelSize = 1;
    private boolean showAltAz = true;
    private boolean showHorizon = true;
    private float downX;
    private float downY;

    public SkyOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setFocusable(true);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        detailPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        markerPaint.setStyle(Paint.Style.STROKE);
        markerPaint.setStrokeWidth(2f);
        reticlePaint.setStyle(Paint.Style.STROKE);
        reticlePaint.setStrokeWidth(1.4f);
        reticlePaint.setColor(0xCCFFFFFF);
        compassPaint.setStyle(Paint.Style.STROKE);
        compassPaint.setStrokeWidth(1f);
        compassPaint.setColor(0xAA69E7FF);
        textPaint.setColor(0xCCFFFFFF);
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

    public void setVisibility(Set<String> visibleObjects, boolean labelsEnabled, boolean starsEnabled,
                              boolean planetsEnabled, boolean satellitesEnabled) {
        this.visibleObjects.clear();
        this.visibleObjects.addAll(visibleObjects);
        this.labelsEnabled = labelsEnabled;
        this.starsEnabled = starsEnabled;
        this.planetsEnabled = planetsEnabled;
        this.satellitesEnabled = satellitesEnabled;
        invalidate();
    }

    public void setDisplayPreferences(int labelDensity, int labelSize, boolean showAltAz,
                                     boolean showHorizon) {
        this.labelDensity = labelDensity;
        this.labelSize = labelSize;
        this.showAltAz = showAltAz;
        this.showHorizon = showHorizon;
        float scale = getResources().getDisplayMetrics().scaledDensity;
        labelPaint.setTextSize((labelSize == 0 ? 12f : labelSize == 2 ? 18f : 15f) * scale);
        detailPaint.setTextSize((labelSize == 0 ? 9f : labelSize == 2 ? 13f : 11f) * scale);
        invalidate();
    }

    public void refreshCatalog() {
        objects.clear();
        for (AstronomyMath.SkyObject object : AstronomyMath.catalog(latitude, longitude, Instant.now())) {
            objects.add(object);
        }
        invalidate();
    }

    public AstronomyMath.SkyObject[] getObjects() {
        return objects.toArray(new AstronomyMath.SkyObject[0]);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawCompass(canvas);
        if (showHorizon) {
            drawHorizon(canvas);
        }
        drawReticle(canvas);
        float density = getResources().getDisplayMetrics().density;
        float horizontalRadians = (float) Math.toRadians(HORIZONTAL_FOV_DEGREES);
        float pixelsPerRadian = getWidth() / (2.0f * (float) Math.tan(horizontalRadians / 2.0f));
        int maximum = labelDensity == 0 ? 6 : labelDensity == 2 ? 30 : 15;
        int drawn = 0;

        for (AstronomyMath.SkyObject object : objects) {
            if (!visibleObjects.contains(object.name) || !isTypeEnabled(object.type) || drawn >= maximum) {
                continue;
            }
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
            drawn++;
        }
    }

    private boolean isTypeEnabled(String type) {
        if (type.equals("Star")) return starsEnabled;
        if (type.equals("Planet")) return planetsEnabled;
        return satellitesEnabled;
    }

    private void drawObject(Canvas canvas, AstronomyMath.SkyObject object, float x, float y,
                            float density) {
        if (!labelsEnabled) {
            markerPaint.setColor(object.color);
            markerPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x, y, 3.5f * density, markerPaint);
            markerPaint.setStyle(Paint.Style.STROKE);
            return;
        }
        float radius = object.type.equals("Star") ? 4.5f * density : 7.0f * density;
        markerPaint.setColor(object.color);
        canvas.drawCircle(x, y, radius, markerPaint);
        canvas.drawLine(x + radius, y, x + radius + 16 * density, y, markerPaint);

        float labelX = x + radius + 22 * density;
        float labelY = y - 3 * density;
        labelPaint.setColor(object.color);
        canvas.drawText(object.name.toUpperCase(java.util.Locale.US), labelX, labelY, labelPaint);
        detailPaint.setColor(0xCCFFFFFF);
        canvas.drawText(object.type + (showAltAz
                        ? String.format(java.util.Locale.US, " · Alt %.1f°", object.altitude) : ""),
                labelX, labelY + 16 * density, detailPaint);
    }

    private void drawCompass(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float centerY = 92 * density;
        float radius = getWidth() * 0.72f;
        float cx = getWidth() / 2f;
        float pixelsPerDegree = radius / 65f;
        for (int degree = -75; degree <= 75; degree += 5) {
            double compassAzimuth = AstronomyMath.normalizeAzimuth(azimuth + degree);
            float x = cx + degree * pixelsPerDegree;
            if (x < -20 || x > getWidth() + 20) continue;
            boolean cardinal = compassAzimuth % 90 < 2.5 || 90 - (compassAzimuth % 90) < 2.5;
            boolean major = compassAzimuth % 15 < 2.5 || 15 - (compassAzimuth % 15) < 2.5;
            float tick = (cardinal ? 14f : major ? 9f : 5f) * density;
            compassPaint.setAlpha(cardinal ? 220 : major ? 170 : 105);
            canvas.drawLine(x, centerY - tick, x, centerY, compassPaint);
            if (major) {
                textPaint.setTextSize((cardinal ? 11f : 9f) * density);
                textPaint.setColor(cardinal ? 0xFFFFFFFF : 0xAAFFFFFF);
                String label = cardinal ? cardinalName(compassAzimuth) : String.valueOf(Math.round(compassAzimuth));
                canvas.drawText(label, x - textPaint.measureText(label) / 2f,
                        centerY + 15 * density, textPaint);
            }
        }
        compassPaint.setAlpha(230);
        compassPaint.setStrokeWidth(2f);
        canvas.drawLine(cx, centerY - 21 * density, cx, centerY + 2 * density, compassPaint);
    }

    private String cardinalName(double value) {
        if (value < 22.5 || value >= 337.5) return "N";
        if (value < 67.5) return "NE";
        if (value < 112.5) return "E";
        if (value < 157.5) return "SE";
        if (value < 202.5) return "S";
        if (value < 247.5) return "SW";
        if (value < 292.5) return "W";
        return "NW";
    }

    private void drawHorizon(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float y = getHeight() / 2f + (float) Math.toRadians(0 - pitch) * getHeight() / 90f;
        compassPaint.setAlpha(80);
        compassPaint.setStrokeWidth(1f);
        canvas.drawLine(0, y, getWidth(), y, compassPaint);
    }

    private void drawReticle(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2.0f;
        float cy = getHeight() / 2.0f;
        float radius = 18.0f * density;
        canvas.drawCircle(cx, cy, radius, reticlePaint);
        canvas.drawLine(cx - radius * 1.5f, cy, cx - radius * 0.6f, cy, reticlePaint);
        canvas.drawLine(cx + radius * 0.6f, cy, cx + radius * 1.5f, cy, reticlePaint);
        canvas.drawLine(cx, cy - radius * 1.5f, cx, cy - radius * 0.6f, reticlePaint);
        canvas.drawLine(cx, cy + radius * 0.6f, cx, cy + radius * 1.5f, reticlePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!simulation) return false;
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
            if (listener != null) listener.onAttitudeChanged(azimuth, pitch, roll);
            invalidate();
            return true;
        }
        return true;
    }
}
