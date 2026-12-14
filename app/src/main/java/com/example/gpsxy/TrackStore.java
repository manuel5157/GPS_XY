package com.example.gpsxy;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.location.Location;

import java.util.ArrayList;
import java.util.List;

final class TrackStore extends SQLiteOpenHelper {
    static final class Track {
        long id, created, duration, resumed;
        String status;
        long durationNow() {
            return duration + ("running".equals(status) ? Math.max(0, System.currentTimeMillis() - resumed) : 0);
        }
    }

    static final class Point {
        double lat, lon;
        float accuracy, speed;
        long time;
        int color;
        boolean breakBefore;
    }

    TrackStore(Context context) {
        super(context, "tracks.db", null, 1);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tracks (id INTEGER PRIMARY KEY AUTOINCREMENT, created INTEGER NOT NULL, "
                + "status TEXT NOT NULL, duration INTEGER NOT NULL, resumed INTEGER NOT NULL, break_next INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE points (id INTEGER PRIMARY KEY AUTOINCREMENT, track_id INTEGER NOT NULL, "
                + "lat REAL NOT NULL, lon REAL NOT NULL, accuracy REAL NOT NULL, speed REAL NOT NULL, "
                + "time INTEGER NOT NULL, color INTEGER NOT NULL, break_before INTEGER NOT NULL, "
                + "FOREIGN KEY(track_id) REFERENCES tracks(id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX points_track ON points(track_id, id)");
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("No existe una migración para la base de datos.");
    }

    long createTrack() {
        ContentValues values = new ContentValues();
        long now = System.currentTimeMillis();
        values.put("created", now);
        values.put("status", "running");
        values.put("duration", 0);
        values.put("resumed", now);
        values.put("break_next", 1);
        return getWritableDatabase().insertOrThrow("tracks", null, values);
    }

    Track activeTrack() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, created, status, duration, resumed FROM tracks WHERE status != 'finished' ORDER BY id DESC LIMIT 1", null)) {
            return c.moveToFirst() ? readTrack(c) : null;
        }
    }

    Track track(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, created, status, duration, resumed FROM tracks WHERE id=?", new String[]{Long.toString(id)})) {
            return c.moveToFirst() ? readTrack(c) : null;
        }
    }

    List<Track> tracks() {
        List<Track> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, created, status, duration, resumed FROM tracks ORDER BY id DESC", null)) {
            while (c.moveToNext()) result.add(readTrack(c));
        }
        return result;
    }

    private Track readTrack(Cursor c) {
        Track track = new Track();
        track.id = c.getLong(0);
        track.created = c.getLong(1);
        track.status = c.getString(2);
        track.duration = c.getLong(3);
        track.resumed = c.getLong(4);
        return track;
    }

    void setStatus(long id, String status) {
        Track current = track(id);
        if (current == null || current.status.equals(status)) return;
        ContentValues values = new ContentValues();
        values.put("duration", current.durationNow());
        values.put("resumed", System.currentTimeMillis());
        values.put("status", status);
        if (!"running".equals(status) || "paused".equals(current.status)) values.put("break_next", 1);
        getWritableDatabase().update("tracks", values, "id=?", new String[]{Long.toString(id)});
    }

    void addPoint(long trackId, Location location, int color) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            boolean breakBefore;
            try (Cursor c = db.rawQuery("SELECT break_next FROM tracks WHERE id=? AND status='running'",
                    new String[]{Long.toString(trackId)})) {
                if (!c.moveToFirst()) return;
                breakBefore = c.getInt(0) != 0;
            }
            ContentValues p = new ContentValues();
            p.put("track_id", trackId);
            p.put("lat", location.getLatitude());
            p.put("lon", location.getLongitude());
            p.put("accuracy", location.hasAccuracy() ? location.getAccuracy() : -1);
            p.put("speed", location.hasSpeed() ? location.getSpeed() : -1);
            p.put("time", location.getTime());
            p.put("color", color);
            p.put("break_before", breakBefore ? 1 : 0);
            db.insertOrThrow("points", null, p);
            ContentValues t = new ContentValues();
            t.put("break_next", 0);
            db.update("tracks", t, "id=?", new String[]{Long.toString(trackId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<Point> points(long trackId) {
        List<Point> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT lat,lon,accuracy,speed,time,color,break_before FROM points WHERE track_id=? ORDER BY id",
                new String[]{Long.toString(trackId)})) {
            while (c.moveToNext()) {
                Point p = new Point();
                p.lat = c.getDouble(0); p.lon = c.getDouble(1);
                p.accuracy = c.getFloat(2); p.speed = c.getFloat(3);
                p.time = c.getLong(4); p.color = c.getInt(5); p.breakBefore = c.getInt(6) != 0;
                result.add(p);
            }
        }
        return result;
    }

    void delete(long id) {
        getWritableDatabase().delete("tracks", "id=?", new String[]{Long.toString(id)});
    }
}
