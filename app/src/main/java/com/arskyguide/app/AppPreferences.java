package com.arskyguide.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** Persistent settings and object visibility for the sky guide. */
public final class AppPreferences {
    private static final String FILE = "sky_guide_preferences";
    private static final String KEY_VISIBLE_OBJECTS = "visible_objects";
    private static final String KEY_LABELS_ENABLED = "labels_enabled";
    private static final String KEY_TRUE_NORTH = "true_north";
    private static final String KEY_LABEL_DENSITY = "label_density";
    private static final String KEY_LABEL_SIZE = "label_size";
    private static final String KEY_SHOW_ALT_AZ = "show_alt_az";
    private static final String KEY_SHOW_HORIZON = "show_horizon";
    private static final String KEY_LATITUDE = "latitude";
    private static final String KEY_LONGITUDE = "longitude";
    private static final String KEY_LOCATION_NAME = "location_name";

    private final SharedPreferences preferences;

    public AppPreferences(Context context) {
        preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public Set<String> visibleObjects(Set<String> allNames) {
        String saved = preferences.getString(KEY_VISIBLE_OBJECTS, null);
        if (saved == null) {
            return new LinkedHashSet<>(allNames);
        }
        Set<String> values = new HashSet<>(Arrays.asList(saved.split("\\|")));
        values.retainAll(allNames);
        return values;
    }

    public void setVisibleObjects(Set<String> names) {
        preferences.edit().putString(KEY_VISIBLE_OBJECTS, String.join("|", names)).apply();
    }

    public boolean labelsEnabled() {
        return preferences.getBoolean(KEY_LABELS_ENABLED, true);
    }

    public void setLabelsEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_LABELS_ENABLED, enabled).apply();
    }

    public boolean trueNorth() {
        return preferences.getBoolean(KEY_TRUE_NORTH, false);
    }

    public void setTrueNorth(boolean enabled) {
        preferences.edit().putBoolean(KEY_TRUE_NORTH, enabled).apply();
    }

    public int labelDensity() {
        return preferences.getInt(KEY_LABEL_DENSITY, 1);
    }

    public void setLabelDensity(int value) {
        preferences.edit().putInt(KEY_LABEL_DENSITY, value).apply();
    }

    public int labelSize() {
        return preferences.getInt(KEY_LABEL_SIZE, 1);
    }

    public void setLabelSize(int value) {
        preferences.edit().putInt(KEY_LABEL_SIZE, value).apply();
    }

    public boolean showAltAz() {
        return preferences.getBoolean(KEY_SHOW_ALT_AZ, true);
    }

    public void setShowAltAz(boolean enabled) {
        preferences.edit().putBoolean(KEY_SHOW_ALT_AZ, enabled).apply();
    }

    public boolean showHorizon() {
        return preferences.getBoolean(KEY_SHOW_HORIZON, true);
    }

    public void setShowHorizon(boolean enabled) {
        preferences.edit().putBoolean(KEY_SHOW_HORIZON, enabled).apply();
    }

    public double latitude() {
        return Double.longBitsToDouble(preferences.getLong(KEY_LATITUDE,
                Double.doubleToRawLongBits(39.7392)));
    }

    public void setLocation(double latitude, double longitude, String name) {
        preferences.edit()
                .putLong(KEY_LATITUDE, Double.doubleToRawLongBits(latitude))
                .putLong(KEY_LONGITUDE, Double.doubleToRawLongBits(longitude))
                .putString(KEY_LOCATION_NAME, name)
                .apply();
    }

    public double longitude() {
        return Double.longBitsToDouble(preferences.getLong(KEY_LONGITUDE,
                Double.doubleToRawLongBits(-104.9903)));
    }

    public String locationName() {
        return preferences.getString(KEY_LOCATION_NAME, "Denver, CO, USA");
    }
}
