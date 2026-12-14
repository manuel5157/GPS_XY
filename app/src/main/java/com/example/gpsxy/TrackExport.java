package com.example.gpsxy;

import java.io.IOException;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class TrackExport {
    private TrackExport() { }

    static void gpx(Writer out, List<TrackStore.Point> points) throws IOException {
        out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<gpx version=\"1.1\" creator=\"GPS XY\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>Recorrido GPS XY</name>");
        boolean segment = false;
        for (TrackStore.Point p : points) {
            if (!segment || p.breakBefore) {
                if (segment) out.write("</trkseg>");
                out.write("<trkseg>");
                segment = true;
            }
            out.write(String.format(Locale.US, "<trkpt lat=\"%.8f\" lon=\"%.8f\"><time>%s</time></trkpt>",
                    p.lat, p.lon, time(p.time)));
        }
        if (segment) out.write("</trkseg>");
        out.write("</trk></gpx>");
    }

    static void kml(Writer out, List<TrackStore.Point> points) throws IOException {
        out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<kml xmlns=\"http://www.opengis.net/kml/2.2\"><Document><name>Recorrido GPS XY</name>");
        TrackStore.Point previous = null;
        for (TrackStore.Point p : points) {
            if (previous == null || p.breakBefore) {
                out.write(String.format(Locale.US,
                        "<Placemark><Point><coordinates>%.8f,%.8f</coordinates></Point></Placemark>", p.lon, p.lat));
            } else {
                int rgb = p.color;
                String color = String.format(Locale.US, "ff%02x%02x%02x",
                        rgb & 0xff, (rgb >> 8) & 0xff, (rgb >> 16) & 0xff);
                out.write(String.format(Locale.US, "<Placemark><Style><LineStyle><color>%s</color>"
                                + "<width>5</width></LineStyle></Style><LineString><coordinates>"
                                + "%.8f,%.8f %.8f,%.8f</coordinates></LineString></Placemark>",
                        color, previous.lon, previous.lat, p.lon, p.lat));
            }
            previous = p;
        }
        out.write("</Document></kml>");
    }

    private static String time(long millis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(millis));
    }
}
