package com.example.gpsxy;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.IBinder;

public final class TrackingService extends Service implements LocationListener {
    static final String UPDATE = "com.example.gpsxy.UPDATE";
    static final String ACTION_REFRESH = "com.example.gpsxy.REFRESH";
    static boolean running;
    private LocationManager locations;
    private TrackStore store;

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        store = new TrackStore(this);
        locations = (LocationManager) getSystemService(LOCATION_SERVICE);
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        manager.createNotificationChannel(new NotificationChannel("tracking", "Seguimiento GPS",
                NotificationManager.IMPORTANCE_LOW));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        TrackStore.Track track = store.activeTrack();
        if (track == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            store.setStatus(track.id, "paused");
            sendUpdate("Se perdió el permiso de ubicación precisa. Recorrido en pausa.");
            stopSelf();
            return START_NOT_STICKY;
        }
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, "tracking")
                .setContentTitle("GPS XY")
                .setContentText("paused".equals(track.status) ? "Recorrido en pausa" : "Registrando recorrido")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pending)
                .setOngoing(true)
                .build();
        startForeground(1, notification);
        locations.removeUpdates(this);
        if ("running".equals(track.status)) {
            if (!locations.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                sendUpdate("Activa el GPS para recibir ubicación.");
            }
            boolean battery = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("battery", false);
            try {
                locations.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                        battery ? 10000L : 1000L, battery ? 5f : 0f, this);
            } catch (IllegalArgumentException | SecurityException e) {
                store.setStatus(track.id, "paused");
                sendUpdate("No se pudo acceder al GPS; recorrido en pausa: " + e.getMessage());
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        sendUpdate(null);
        return START_STICKY;
    }

    @Override public void onLocationChanged(Location location) {
        TrackStore.Track track = store.activeTrack();
        if (track != null && "running".equals(track.status)) {
            int color = getSharedPreferences("settings", MODE_PRIVATE).getInt("color", 0xff1565c0);
            store.addPoint(track.id, location, color);
            sendUpdate(null);
        }
    }

    @Override public void onProviderDisabled(String provider) {
        sendUpdate("El GPS está desactivado; activa la ubicación del teléfono.");
    }

    @Override public void onProviderEnabled(String provider) {
        sendUpdate("GPS activado; esperando señal.");
    }

    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        running = false;
        locations.removeUpdates(this);
        store.close();
        super.onDestroy();
    }

    private void sendUpdate(String message) {
        Intent intent = new Intent(UPDATE).setPackage(getPackageName());
        if (message != null) intent.putExtra("message", message);
        sendBroadcast(intent);
    }
}
