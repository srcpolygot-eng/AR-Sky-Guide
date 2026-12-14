package com.arskyguide.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButtonToggleGroup;

import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends AppCompatActivity implements SensorEventListener {
    private PreviewView previewView;
    private SkyOverlayView overlayView;
    private TextView headingText;
    private TextView statusText;
    private TextView attitudeText;
    private View simControls;
    private SensorManager sensorManager;
    private Sensor rotationVectorSensor;
    private float[] rotationMatrix = new float[9];
    private ExecutorService cameraExecutor;
    private boolean simulation;
    private double azimuth = 180.0;
    private double pitch = 20.0;
    private double roll = 0.0;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else {
                    statusText.setText("Camera denied — labels remain visible over a dark sky");
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        previewView = findViewById(R.id.cameraPreview);
        overlayView = findViewById(R.id.skyOverlay);
        headingText = findViewById(R.id.headingText);
        statusText = findViewById(R.id.statusText);
        attitudeText = findViewById(R.id.attitudeText);
        simControls = findViewById(R.id.simControls);

        cameraExecutor = Executors.newSingleThreadExecutor();
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);

        overlayView.setListener((newAzimuth, newPitch, newRoll) -> {
            azimuth = newAzimuth;
            pitch = newPitch;
            roll = newRoll;
            updateAttitudeText();
        });
        overlayView.setAttitude(azimuth, pitch, roll);
        overlayView.refreshCatalog();
        updateAttitudeText();

        MaterialButtonToggleGroup toggle = findViewById(R.id.simToggle);
        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            simulation = checkedId == R.id.simulateButton;
            overlayView.setSimulation(simulation);
            simControls.setVisibility(simulation ? View.VISIBLE : View.GONE);
            if (simulation) {
                statusText.setText("Simulator active — drag the sky to change attitude");
            } else {
                statusText.setText("Live rotation-vector tracking");
            }
        });

        findViewById(R.id.resetButton).setOnClickListener(view -> {
            azimuth = 180.0;
            pitch = 20.0;
            roll = 0.0;
            overlayView.setAttitude(azimuth, pitch, roll);
            updateAttitudeText();
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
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
                statusText.setText("Camera unavailable — using the dark-sky overlay");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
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
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (simulation || event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) {
            return;
        }
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        AstronomyMath.Attitude attitude = AstronomyMath.attitudeFromRotationMatrix(rotationMatrix);
        azimuth = attitude.azimuth;
        pitch = attitude.pitch;
        roll = attitude.roll;
        overlayView.setAttitude(azimuth, pitch, roll);
        updateAttitudeText();
    }

    private void updateAttitudeText() {
        headingText.setText(String.format(Locale.US, "Az %.0f°  Alt %.0f°", azimuth, pitch));
        attitudeText.setText(String.format(Locale.US,
                "Azimuth %.0f° · Pitch %.0f° · Roll %.0f°", azimuth, pitch, roll));
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // The app remains useful with the last valid attitude.
    }
}
