package com.arskyguide.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public final class MainActivity extends AppCompatActivity implements SensorEventListener {
    private PreviewView previewView;
    private SkyOverlayView overlayView;
    private AttitudeIndicatorView attitudeIndicator;
    private TextView headingText;
    private TextView statusText;
    private TextView modeText;
    private TextView azimuthValue;
    private TextView pitchValue;
    private TextView rollValue;
    private TextView simTimeText;
    private View simControls;
    private SensorManager sensorManager;
    private Sensor rotationVectorSensor;
    private float[] rotationMatrix = new float[9];
    private AppPreferences preferences;
    private boolean simulation;
    private double azimuth = 142.4;
    private double pitch = 34.8;
    private double roll = -2.1;
    private double playbackSpeed = 1.0;
    private int simulatedMinutes = 1065;
    private Set<String> visibleObjects = new LinkedHashSet<>();
    private boolean labelsEnabled = true;
    private boolean starsEnabled = true;
    private boolean planetsEnabled = true;
    private boolean satellitesEnabled = true;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) startCamera();
                else statusText.setText("CAMERA DENIED · DARK-SKY OVERLAY");
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        preferences = new AppPreferences(this);

        previewView = findViewById(R.id.cameraPreview);
        overlayView = findViewById(R.id.skyOverlay);
        attitudeIndicator = findViewById(R.id.attitudeIndicator);
        headingText = findViewById(R.id.headingText);
        statusText = findViewById(R.id.statusText);
        modeText = findViewById(R.id.modeText);
        azimuthValue = findViewById(R.id.azimuthValue);
        pitchValue = findViewById(R.id.pitchValue);
        rollValue = findViewById(R.id.rollValue);
        simTimeText = findViewById(R.id.simTimeText);
        simControls = findViewById(R.id.simControls);

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        overlayView.setListener((newAzimuth, newPitch, newRoll) -> {
            azimuth = newAzimuth;
            pitch = newPitch;
            roll = newRoll;
            updateAttitudeText();
        });
        overlayView.setAttitude(azimuth, pitch, roll);
        attitudeIndicator.setAttitude(azimuth, pitch, roll);
        applyPreferences();
        updateAttitudeText();

        MaterialButtonToggleGroup toggle = findViewById(R.id.simToggle);
        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            simulation = checkedId == R.id.simulateButton;
            overlayView.setSimulation(simulation);
            simControls.setVisibility(simulation ? View.VISIBLE : View.GONE);
            modeText.setText(simulation ? "SIMULATOR MODE · SIMULATING SENSOR"
                    : (preferences.trueNorth() ? "LIVE · TRUE NORTH" : "LIVE · GPS LOCK"));
            statusText.setText(simulation ? "DRAG SKY TO SIMULATE ATTITUDE" : "3D FIX · MEDIUM PRECISION");
            if (simulation) updateSimulationTime();
        });

        findViewById(R.id.filterButton).setOnClickListener(view -> showFilterSheet());
        findViewById(R.id.settingsButton).setOnClickListener(view ->
                startActivity(new Intent(this, SettingsActivity.class)));

        SeekBar time = findViewById(R.id.timeSeekBar);
        time.setProgress(simulatedMinutes);
        time.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                simulatedMinutes = progress;
                updateSimulationTime();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        MaterialButtonToggleGroup speed = findViewById(R.id.speedToggle);
        speed.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.speed025x) playbackSpeed = 0.25;
            else if (checkedId == R.id.speed1x) playbackSpeed = 1.0;
            else if (checkedId == R.id.speed4x) playbackSpeed = 4.0;
            else playbackSpeed = 10.0;
        });

        findViewById(R.id.simResetButton).setOnClickListener(view -> {
            azimuth = 142.4;
            pitch = 34.8;
            roll = -2.1;
            simulatedMinutes = 1065;
            time.setProgress(simulatedMinutes);
            overlayView.setAttitude(azimuth, pitch, roll);
            attitudeIndicator.setAttitude(azimuth, pitch, roll);
            updateAttitudeText();
            updateSimulationTime();
        });
        findViewById(R.id.applyButton).setOnClickListener(view -> {
            toggle.check(R.id.liveButton);
            statusText.setText("SIMULATED ATTITUDE APPLIED");
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) startCamera();
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
    }

    private void applyPreferences() {
        double latitude = preferences.latitude();
        double longitude = preferences.longitude();
        overlayView.setLocation(latitude, longitude);
        Set<String> allNames = new LinkedHashSet<>();
        for (AstronomyMath.SkyObject object : overlayView.getObjects()) allNames.add(object.name);
        visibleObjects = preferences.visibleObjects(allNames);
        labelsEnabled = preferences.labelsEnabled();
        overlayView.setVisibility(visibleObjects, labelsEnabled, starsEnabled, planetsEnabled, satellitesEnabled);
        overlayView.setDisplayPreferences(preferences.labelDensity(), preferences.labelSize(),
                preferences.showAltAz(), preferences.showHorizon());
        modeText.setText(preferences.trueNorth() ? "LIVE · TRUE NORTH" : "LIVE · GPS LOCK");
    }

    private void showFilterSheet() {
        ObjectFilterDialog dialog = new ObjectFilterDialog(this, overlayView.getObjects(), visibleObjects,
                (selected, labels, stars, planets, satellites) -> {
                    visibleObjects = selected;
                    labelsEnabled = labels;
                    starsEnabled = stars;
                    planetsEnabled = planets;
                    satellitesEnabled = satellites;
                    preferences.setVisibleObjects(selected);
                    preferences.setLabelsEnabled(labels);
                    overlayView.setVisibility(selected, labels, stars, planets, satellites);
                    statusText.setText(selected.size() + " OBJECTS VISIBLE");
                });
        dialog.show();
    }

    private void startCamera() {
        ProcessCameraProvider.getInstance(this).addListener(() -> {
            try {
                ProcessCameraProvider provider = ProcessCameraProvider.getInstance(this).get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview);
            } catch (Exception exception) {
                statusText.setText("CAMERA UNAVAILABLE · DARK-SKY OVERLAY");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyPreferences();
        if (rotationVectorSensor != null) {
            sensorManager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (simulation || event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) return;
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        AstronomyMath.Attitude attitude = AstronomyMath.attitudeFromRotationMatrix(rotationMatrix);
        azimuth = attitude.azimuth;
        pitch = attitude.pitch;
        roll = attitude.roll;
        overlayView.setAttitude(azimuth, pitch, roll);
        attitudeIndicator.setAttitude(azimuth, pitch, roll);
        updateAttitudeText();
    }

    private void updateAttitudeText() {
        String cardinal = cardinalName(azimuth);
        headingText.setText(String.format(Locale.US, "AZ %.1f° %s   ALT %+.1f°", azimuth, cardinal, pitch));
        azimuthValue.setText(String.format(Locale.US, "%.1f°", azimuth));
        pitchValue.setText(String.format(Locale.US, "%+.1f°", pitch));
        rollValue.setText(String.format(Locale.US, "%+.1f°", roll));
        attitudeIndicator.setAttitude(azimuth, pitch, roll);
    }

    private void updateSimulationTime() {
        Instant simulated = Instant.now().plusSeconds((long) (simulatedMinutes * 60L * playbackSpeed));
        simTimeText.setText("SIMULATED TIME  " + DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .withZone(ZoneId.systemDefault()).format(simulated));
    }

    private static String cardinalName(double value) {
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return names[(int) Math.round(AstronomyMath.normalizeAzimuth(value) / 45.0) % 8];
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
