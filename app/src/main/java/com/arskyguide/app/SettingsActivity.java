package com.arskyguide.app;

import android.Manifest;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.TextView;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.switchmaterial.SwitchMaterial;

/** Location, display, north-reference, and calibration preferences. */
public final class SettingsActivity extends AppCompatActivity {
    private AppPreferences preferences;
    private TextView locationName;

    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    useCurrentLocation();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        preferences = new AppPreferences(this);
        locationName = findViewById(R.id.locationName);
        locationName.setText(preferences.locationName() + " · GPS LOCK");

        findViewById(R.id.backButton).setOnClickListener(view -> finish());
        MaterialButton useCurrent = findViewById(R.id.useCurrentLocationButton);
        useCurrent.setOnClickListener(view -> requestCurrentLocation());
        findViewById(R.id.manualCoordinatesButton).setOnClickListener(view -> showManualCoordinates());

        MaterialButtonToggleGroup north = findViewById(R.id.northToggle);
        north.check(preferences.trueNorth() ? R.id.trueNorthButton : R.id.magneticNorthButton);
        north.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                preferences.setTrueNorth(checkedId == R.id.trueNorthButton);
            }
        });

        TextView density = findViewById(R.id.densityValue);
        density.setText(densityLabel(preferences.labelDensity()));
        density.setOnClickListener(view -> {
            int next = (preferences.labelDensity() + 1) % 3;
            preferences.setLabelDensity(next);
            density.setText(densityLabel(next));
        });

        TextView textSize = findViewById(R.id.textSizeValue);
        textSize.setText(textSizeLabel(preferences.labelSize()));
        textSize.setOnClickListener(view -> {
            int next = (preferences.labelSize() + 1) % 3;
            preferences.setLabelSize(next);
            textSize.setText(textSizeLabel(next));
        });

        SwitchMaterial altAz = findViewById(R.id.altAzSwitch);
        altAz.setChecked(preferences.showAltAz());
        altAz.setOnCheckedChangeListener((button, checked) -> preferences.setShowAltAz(checked));
        SwitchMaterial horizon = findViewById(R.id.horizonSwitch);
        horizon.setChecked(preferences.showHorizon());
        horizon.setOnCheckedChangeListener((button, checked) -> preferences.setShowHorizon(checked));
    }

    private void requestCurrentLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            useCurrentLocation();
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    private void useCurrentLocation() {
        LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (manager == null) {
            return;
        }
        Location location = manager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (location == null) {
            location = manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        }
        if (location != null) {
            String name = String.format(java.util.Locale.US, "Current location · %.4f° N, %.4f° E",
                    location.getLatitude(), location.getLongitude());
            preferences.setLocation(location.getLatitude(), location.getLongitude(), "Current location");
            locationName.setText(name);
        }
    }

    private void showManualCoordinates() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_manual_coordinates);
        EditText latitude = dialog.findViewById(R.id.latitudeInput);
        EditText longitude = dialog.findViewById(R.id.longitudeInput);
        latitude.setText(String.valueOf(preferences.latitude()));
        longitude.setText(String.valueOf(preferences.longitude()));
        dialog.findViewById(R.id.cancelCoordinatesButton).setOnClickListener(view -> dialog.dismiss());
        dialog.findViewById(R.id.saveCoordinatesButton).setOnClickListener(view -> {
            try {
                double lat = Double.parseDouble(latitude.getText().toString());
                double lon = Double.parseDouble(longitude.getText().toString());
                if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                    latitude.setError("Latitude must be −90..90");
                    return;
                }
                preferences.setLocation(lat, lon, "Manual location");
                locationName.setText("Manual location · " + lat + ", " + lon);
                dialog.dismiss();
            } catch (NumberFormatException exception) {
                latitude.setError("Enter valid coordinates");
            }
        });
        dialog.setOnShowListener(ignored -> {
            Window window = dialog.getWindow();
            if (window != null) window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        });
        dialog.show();
    }

    private static String densityLabel(int value) {
        if (value == 0) return "Sparse";
        if (value == 2) return "Dense";
        return "Balanced";
    }

    private static String textSizeLabel(int value) {
        if (value == 0) return "Small";
        if (value == 2) return "Large";
        return "Medium";
    }
}
