package com.example.gpsxy;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_LOCATION = 10;
    private static final int REQUEST_EXPORT_GPX = 11;
    private static final int REQUEST_EXPORT_KML = 12;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TrackStore store;
    private SharedPreferences settings;
    private TextView status, coordinates, stats;
    private Button start, pause, finish, color;
    private WebView map;
    private boolean mapReady;
    private long selectedId = -1;
    private long exportId = -1;
    private double displayedDistance;
    private float displayedSpeed = -1;
    private long lastPointTime;
    private final Runnable clock = new Runnable() {
        @Override public void run() {
            updateStats();
            handler.postDelayed(this, 1000);
        }
    };
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String message = intent.getStringExtra("message");
            if (message != null) toast(message);
            refresh();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new TrackStore(this);
        settings = getSharedPreferences("settings", MODE_PRIVATE);
        TrackStore.Track interrupted = store.activeTrack();
        if (interrupted != null && "running".equals(interrupted.status) && !TrackingService.running) {
            store.setStatus(interrupted.id, "paused");
            toast("El seguimiento se interrumpió. Pulsa Reanudar para continuarlo.");
        }
        if (state != null) {
            selectedId = state.getLong("selectedId", -1);
            exportId = state.getLong("exportId", -1);
        }
        if (selectedId == -1) {
            TrackStore.Track active = store.activeTrack();
            if (active != null) selectedId = active.id;
        }
        buildUi();
        IntentFilter filter = new IntentFilter(TrackingService.UPDATE);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
        refresh();
        handler.post(clock);
    }

    private void buildUi() {
        boolean dark = settings.getBoolean("dark", false);
        int bg = dark ? Color.rgb(25, 30, 36) : Color.WHITE;
        int fg = dark ? Color.WHITE : Color.rgb(25, 30, 36);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        int pad = dp(8);
        root.setPadding(pad, pad, pad, pad);
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                view.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + bars.bottom);
                return insets;
            });
        }
        status = text(fg, 15);
        coordinates = text(fg, 15);
        stats = text(fg, 14);
        root.addView(status);
        root.addView(coordinates);
        root.addView(stats);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout actions = new LinearLayout(this);
        scroll.addView(actions);
        start = button(actions, "Iniciar", v -> startOrResume());
        pause = button(actions, "Pausar", v -> pause());
        finish = button(actions, "Finalizar", v -> finishTrack());
        color = button(actions, "Color", v -> chooseColor());
        button(actions, "Recorridos", v -> chooseTrack());
        button(actions, "Exportar", v -> chooseExport());
        button(actions, "Borrar", v -> deleteTrack());
        button(actions, "Opciones", v -> options());
        root.addView(scroll);

        map = new WebView(this);
        map.setBackgroundColor(bg);
        map.getSettings().setJavaScriptEnabled(true);
        map.getSettings().setAllowFileAccess(false);
        map.getSettings().setAllowContentAccess(false);
        map.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                mapReady = true;
                renderMap();
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("https".equals(uri.getScheme())) {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                }
                return true;
            }
        });
        root.addView(map, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        map.loadUrl("file:///android_asset/map.html");
    }

    private TextView text(int color, int size) {
        TextView view = new TextView(this);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setPadding(dp(4), dp(2), dp(4), dp(2));
        return view;
    }

    private Button button(LinearLayout parent, String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(listener);
        parent.addView(button);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void startOrResume() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            new AlertDialog.Builder(this).setTitle("Permisos de ubicación")
                    .setMessage("La ubicación precisa permite mostrar tus coordenadas y registrar el recorrido, "
                            + "incluso con la pantalla apagada. La notificación indica cuándo está activo.")
                    .setPositiveButton("Continuar", (dialog, which) -> requestLocationPermissions())
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        TrackStore.Track active = store.activeTrack();
        if (active == null) {
            selectedId = store.createTrack();
        } else {
            selectedId = active.id;
            store.setStatus(active.id, "running");
        }
        startTrackingService();
        refresh();
    }

    private void requestLocationPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS}, REQUEST_LOCATION);
        } else {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATION);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQUEST_LOCATION) {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                if (Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    toast("Las notificaciones están desactivadas; revisa los servicios activos de Android.");
                }
                startOrResume();
            } else {
                toast("Se requiere ubicación precisa para registrar el recorrido. Revisa los permisos de la aplicación.");
            }
        }
    }

    private void startTrackingService() {
        try {
            startForegroundService(new Intent(this, TrackingService.class).setAction(TrackingService.ACTION_REFRESH));
        } catch (IllegalStateException | SecurityException e) {
            TrackStore.Track active = store.activeTrack();
            if (active != null) store.setStatus(active.id, "paused");
            toast("No se pudo iniciar el seguimiento: " + e.getMessage());
        }
    }

    private void pause() {
        TrackStore.Track active = store.activeTrack();
        if (active == null || !"running".equals(active.status)) return;
        store.setStatus(active.id, "paused");
        startTrackingService();
        refresh();
    }

    private void finishTrack() {
        TrackStore.Track active = store.activeTrack();
        if (active == null) return;
        store.setStatus(active.id, "finished");
        stopService(new Intent(this, TrackingService.class));
        selectedId = active.id;
        refresh();
        toast("Recorrido guardado en el teléfono.");
    }

    private void chooseColor() {
        String[] names = {"Azul", "Rojo", "Verde", "Naranja", "Morado", "Negro", "Rosa", "Celeste"};
        int[] colors = {0xff1565c0, 0xffd32f2f, 0xff2e7d32, 0xffef6c00,
                0xff7b1fa2, 0xff212121, 0xffc2185b, 0xff00838f};
        new AlertDialog.Builder(this).setTitle("Color de los próximos tramos").setItems(names, (dialog, which) -> {
            settings.edit().putInt("color", colors[which]).apply();
            refresh();
            toast("El nuevo color se aplicará a los próximos tramos.");
        }).setNegativeButton("Cancelar", null).show();
    }

    private void chooseTrack() {
        List<TrackStore.Track> tracks = store.tracks();
        if (tracks.isEmpty()) {
            toast("Todavía no hay recorridos.");
            return;
        }
        String[] names = new String[tracks.size()];
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        for (int i = 0; i < tracks.size(); i++) {
            TrackStore.Track track = tracks.get(i);
            String state = "running".equals(track.status) ? " · activo"
                    : "paused".equals(track.status) ? " · pausado" : "";
            names[i] = "Recorrido " + format.format(new Date(track.created)) + state;
        }
        new AlertDialog.Builder(this).setTitle("Recorridos guardados").setItems(names, (dialog, which) -> {
            selectedId = tracks.get(which).id;
            refresh();
        }).setNegativeButton("Cancelar", null).show();
    }

    private void deleteTrack() {
        TrackStore.Track selected = store.track(selectedId);
        if (selected == null) {
            toast("Selecciona un recorrido.");
            return;
        }
        if (!"finished".equals(selected.status)) {
            toast("Finaliza el recorrido antes de borrarlo.");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Borrar recorrido")
                .setMessage("Esta acción eliminará el recorrido del teléfono.")
                .setPositiveButton("Borrar", (dialog, which) -> {
                    store.delete(selected.id);
                    selectedId = -1;
                    refresh();
                }).setNegativeButton("Cancelar", null).show();
    }

    private void chooseExport() {
        if (store.track(selectedId) == null) {
            toast("Selecciona un recorrido.");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Exportar recorrido")
                .setItems(new String[]{"GPX", "KML"}, (dialog, which) -> {
                    exportId = selectedId;
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType(which == 0 ? "application/gpx+xml" : "application/vnd.google-earth.kml+xml");
                    intent.putExtra(Intent.EXTRA_TITLE, "recorrido-" + exportId + (which == 0 ? ".gpx" : ".kml"));
                    startActivityForResult(intent, which == 0 ? REQUEST_EXPORT_GPX : REQUEST_EXPORT_KML);
                }).setNegativeButton("Cancelar", null).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if ((requestCode != REQUEST_EXPORT_GPX && requestCode != REQUEST_EXPORT_KML)
                || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (store.track(exportId) == null) {
            toast("El recorrido ya no existe.");
            return;
        }
        try (OutputStream stream = getContentResolver().openOutputStream(data.getData())) {
            if (stream == null) throw new IOException("No se pudo abrir el archivo.");
            try (Writer writer = new OutputStreamWriter(stream, "UTF-8")) {
                List<TrackStore.Point> points = store.points(exportId);
                if (requestCode == REQUEST_EXPORT_GPX) TrackExport.gpx(writer, points);
                else TrackExport.kml(writer, points);
            }
            toast("Recorrido exportado.");
        } catch (IOException | SecurityException e) {
            toast("Error al exportar: " + e.getMessage());
        }
    }

    private void options() {
        String[] options = {"Modo oscuro", "Ahorrar batería (menos actualizaciones)", "Mostrar UTM"};
        boolean[] checked = {settings.getBoolean("dark", false), settings.getBoolean("battery", false),
                settings.getBoolean("utm", false)};
        new AlertDialog.Builder(this).setTitle("Opciones")
                .setMultiChoiceItems(options, checked, (dialog, which, value) -> checked[which] = value)
                .setPositiveButton("Guardar", (dialog, which) -> {
                    boolean darkChanged = checked[0] != settings.getBoolean("dark", false);
                    boolean batteryChanged = checked[1] != settings.getBoolean("battery", false);
                    settings.edit().putBoolean("dark", checked[0]).putBoolean("battery", checked[1])
                            .putBoolean("utm", checked[2]).apply();
                    if (batteryChanged && store.activeTrack() != null) startTrackingService();
                    if (darkChanged) recreate(); else refresh();
                }).setNegativeButton("Cancelar", null).show();
    }

    private void refresh() {
        TrackStore.Track active = store.activeTrack();
        TrackStore.Track selected = store.track(selectedId);
        start.setText(active != null && "paused".equals(active.status) ? "Reanudar" : "Iniciar");
        start.setEnabled(active == null || "paused".equals(active.status));
        pause.setEnabled(active != null && "running".equals(active.status));
        finish.setEnabled(active != null);
        int selectedColor = settings.getInt("color", 0xff1565c0);
        color.setTextColor(selectedColor);
        List<TrackStore.Point> points = selected == null ? java.util.Collections.emptyList() : store.points(selected.id);
        if (points.isEmpty()) {
            coordinates.setText(selected == null ? "Selecciona o inicia un recorrido." : "Esperando ubicación GPS...");
        } else {
            TrackStore.Point p = points.get(points.size() - 1);
            String accuracy = p.accuracy >= 0 ? String.format(Locale.US, "%.0f m", p.accuracy) : "desconocida";
            String position = String.format(Locale.US, "X (longitud): %.6f  Y (latitud): %.6f\nPrecisión: %s",
                    p.lon, p.lat, accuracy);
            if (settings.getBoolean("utm", false)) position += "\n" + Utm.format(p.lat, p.lon);
            coordinates.setText(position);
        }
        updateStats(points);
        updateStats();
        renderMap(points);
    }

    private void updateStats() {
        TrackStore.Track selected = store.track(selectedId);
        TrackStore.Track active = store.activeTrack();
        String activeText = active == null ? "Sin seguimiento activo"
                : "running".equals(active.status) ? "Registrando" : "En pausa";
        if (active != null && "running".equals(active.status)) {
            LocationManager locations = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (!locations.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                activeText = "GPS desactivado";
            } else if (active.id == selectedId && (lastPointTime == 0
                    || System.currentTimeMillis() - lastPointTime > 30000)) {
                activeText = "Esperando señal GPS";
            }
        }
        String viewing = selected == null ? "Sin recorrido seleccionado" : "Mostrando recorrido #" + selected.id;
        status.setText(activeText + " · " + viewing);
        long seconds = selected == null ? 0 : selected.durationNow() / 1000;
        String speed = displayedSpeed >= 0
                ? String.format(Locale.US, "%.1f km/h", displayedSpeed * 3.6) : "—";
        stats.setText(String.format(Locale.US, "Distancia: %.2f km · Tiempo: %02d:%02d:%02d · Última velocidad: %s",
                displayedDistance / 1000, seconds / 3600, (seconds / 60) % 60, seconds % 60, speed));
    }

    private void updateStats(List<TrackStore.Point> points) {
        double distance = 0;
        TrackStore.Point previous = null;
        float[] result = new float[1];
        for (TrackStore.Point p : points) {
            if (previous != null && !p.breakBefore) {
                Location.distanceBetween(previous.lat, previous.lon, p.lat, p.lon, result);
                distance += result[0];
            }
            previous = p;
        }
        displayedDistance = distance;
        displayedSpeed = previous == null ? -1 : previous.speed;
        lastPointTime = previous == null ? 0 : previous.time;
    }

    private void renderMap() {
        renderMap(store.track(selectedId) == null ? java.util.Collections.emptyList() : store.points(selectedId));
    }

    private void renderMap(List<TrackStore.Point> points) {
        if (!mapReady) return;
        JSONArray json = new JSONArray();
        try {
            for (TrackStore.Point p : points) {
                JSONObject item = new JSONObject();
                item.put("lat", p.lat);
                item.put("lon", p.lon);
                item.put("color", String.format(Locale.US, "#%06x", p.color & 0xffffff));
                item.put("breakBefore", p.breakBefore);
                json.put(item);
            }
        } catch (JSONException e) {
            toast("No se pudo mostrar el recorrido: " + e.getMessage());
            return;
        }
        map.evaluateJavascript("if (window.showTrack) window.showTrack(" + selectedId + "," + json + ")", null);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putLong("selectedId", selectedId);
        outState.putLong("exportId", exportId);
        super.onSaveInstanceState(outState);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(clock);
        unregisterReceiver(receiver);
        map.destroy();
        store.close();
        super.onDestroy();
    }
}
