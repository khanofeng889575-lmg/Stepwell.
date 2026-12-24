package com.stepwell.app;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Locale;

public class MainActivity extends Activity implements SensorEventListener {
    private SharedPreferences data;
    private SensorManager sensors;
    private Sensor counter;
    private TextView steps, details, status, water, history;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        data = getSharedPreferences("stepwell", MODE_PRIVATE);
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        counter = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);

        text(page, 28).setText("StepWell");
        steps = text(page, 56);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        page.addView(progress);
        details = text(page, 18);
        status = text(page, 14);
        button(page, "Goal -1000", () -> changeGoal(-1000));
        button(page, "Goal +1000", () -> changeGoal(1000));
        water = text(page, 18);
        button(page, "Add glass of water", () -> {
            String key = "water_" + LocalDate.now();
            data.edit().putInt(key, data.getInt(key, 0) + 1).apply();
            show();
        });
        history = text(page, 16);

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        setContentView(scroll);

        if (!allowed()) {
            requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, 1);
        }
    }

    private boolean allowed() {
        return Build.VERSION.SDK_INT < 29
                || checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private TextView text(LinearLayout page, int size) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, 12, 0, 12);
        page.addView(view);
        return view;
    }

    private void button(LinearLayout page, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> action.run());
        page.addView(b);
    }

    private void changeGoal(int by) {
        int goal = Math.max(1000, data.getInt("goal", 10000) + by);
        data.edit().putInt("goal", goal).apply();
        show();
    }

    private void listen() {
        sensors.unregisterListener(this);
        if (counter != null && allowed()) {
            sensors.registerListener(this, counter, SensorManager.SENSOR_DELAY_UI);
        }
        show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        listen();
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensors.unregisterListener(this);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        listen();
    }

    /* The sensor gives total steps since the phone started. */
    @Override
    public void onSensorChanged(SensorEvent event) {
        long total = (long) event.values[0];
        long last = data.getLong("last", -1);
        long added = last < 0 ? 0 : total >= last ? total - last : total;
        String key = "steps_" + LocalDate.now();
        data.edit().putLong("last", total).putLong(key, data.getLong(key, 0) + added).apply();
        show();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void show() {
        LocalDate today = LocalDate.now();
        long count = data.getLong("steps_" + today, 0);
        int goal = data.getInt("goal", 10000);
        steps.setText(String.format(Locale.US, "%,d", count));
        progress.setMax(goal);
        progress.setProgress((int) Math.min(count, goal));
        double km = count * 0.0007;
        details.setText(String.format(Locale.US, "Goal %,d steps\nAbout %.1f km, %.0f kcal", goal, km, count * 0.04));
        if (counter == null) status.setText("This phone has no step sensor.");
        else if (!allowed()) status.setText("Allow physical activity permission in phone settings.");
        else status.setText("Step sensor is on. Walk to see the count change.");
        water.setText("Water today: " + data.getInt("water_" + today, 0) + " glasses");
        StringBuilder week = new StringBuilder("Last 7 days");
        for (int i = 0; i < 7; i++) {
            LocalDate day = today.minusDays(i);
            week.append(String.format(Locale.US, "\n%s: %,d", day, data.getLong("steps_" + day, 0)));
        }
        history.setText(week);
    }
}
