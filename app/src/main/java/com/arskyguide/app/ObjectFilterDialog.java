package com.arskyguide.app;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Searchable category and per-object visibility sheet. */
public final class ObjectFilterDialog extends Dialog {
    public interface Listener {
        void onFilterApplied(Set<String> visibleObjects, boolean labelsEnabled,
                             boolean starsEnabled, boolean planetsEnabled, boolean satellitesEnabled);
    }

    private final AstronomyMath.SkyObject[] objects;
    private final Set<String> selected;
    private final Listener listener;
    private final Map<String, SwitchMaterial> switches = new LinkedHashMap<>();
    private LinearLayout list;

    public ObjectFilterDialog(android.content.Context context, AstronomyMath.SkyObject[] objects,
                              Set<String> selected, Listener listener) {
        super(context);
        this.objects = objects;
        this.selected = new LinkedHashSet<>(selected);
        this.listener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_object_filter);
        Window window = getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawableResource(R.color.panel);
        }

        list = findViewById(R.id.objectList);
        EditText search = findViewById(R.id.searchEditText);
        CheckBox stars = findViewById(R.id.starsCheck);
        CheckBox planets = findViewById(R.id.planetsCheck);
        CheckBox satellites = findViewById(R.id.satellitesCheck);
        CheckBox labels = findViewById(R.id.labelsCheck);

        for (AstronomyMath.SkyObject object : objects) {
            View row = LayoutInflater.from(getContext()).inflate(R.layout.item_filter_object, list, false);
            TextView name = row.findViewById(R.id.objectName);
            TextView details = row.findViewById(R.id.objectDetails);
            SwitchMaterial toggle = row.findViewById(R.id.objectSwitch);
            View icon = row.findViewById(R.id.objectIcon);
            name.setText(object.name);
            details.setText(String.format(Locale.US, "%s · Mag %+.2f · Alt %+.1f°",
                    object.type, object.magnitude, object.altitude));
            icon.setBackgroundResource(object.type.equals("Star") ? R.drawable.object_dot_star
                    : object.type.equals("Planet") ? R.drawable.object_dot_planet : R.drawable.object_dot_satellite);
            toggle.setChecked(selected.contains(object.name));
            toggle.setOnCheckedChangeListener((button, checked) -> {
                if (checked) {
                    selected.add(object.name);
                } else {
                    selected.remove(object.name);
                }
            });
            switches.put(object.name, toggle);
            list.addView(row);
        }

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { filter(s.toString()); }
        });

        MaterialButton done = findViewById(R.id.doneButton);
        done.setOnClickListener(view -> {
            listener.onFilterApplied(new LinkedHashSet<>(selected), labels.isChecked(),
                    stars.isChecked(), planets.isChecked(), satellites.isChecked());
            dismiss();
        });
    }

    private void filter(String query) {
        String normalized = query.toLowerCase(Locale.US);
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            TextView name = row.findViewById(R.id.objectName);
            row.setVisibility(name.getText().toString().toLowerCase(Locale.US).contains(normalized)
                    ? View.VISIBLE : View.GONE);
        }
    }
}
