package com.example.gpsxy;

import java.util.Locale;

final class Utm {
    private Utm() { }

    static String format(double lat, double lon) {
        if (lat < -80 || lat > 84 || lon < -180 || lon > 180) return "UTM no disponible en esta ubicación";
        int zone = Math.min(60, (int) Math.floor((lon + 180) / 6) + 1);
        if (lat >= 56 && lat < 64 && lon >= 3 && lon < 12) zone = 32;
        if (lat >= 72 && lat < 84) {
            if (lon >= 0 && lon < 9) zone = 31;
            else if (lon < 21 && lon >= 9) zone = 33;
            else if (lon < 33 && lon >= 21) zone = 35;
            else if (lon < 42 && lon >= 33) zone = 37;
        }
        double a = 6378137.0, eccentricity = 0.00669437999014, k0 = 0.9996;
        double phi = Math.toRadians(lat), lambda = Math.toRadians(lon);
        double central = Math.toRadians(zone * 6 - 183);
        double ep2 = eccentricity / (1 - eccentricity);
        double n = a / Math.sqrt(1 - eccentricity * Math.sin(phi) * Math.sin(phi));
        double t = Math.tan(phi) * Math.tan(phi);
        double c = ep2 * Math.cos(phi) * Math.cos(phi);
        double aa = Math.cos(phi) * (lambda - central);
        double e2 = eccentricity * eccentricity, e3 = e2 * eccentricity;
        double m = a * ((1 - eccentricity / 4 - 3 * e2 / 64 - 5 * e3 / 256) * phi
                - (3 * eccentricity / 8 + 3 * e2 / 32 + 45 * e3 / 1024) * Math.sin(2 * phi)
                + (15 * e2 / 256 + 45 * e3 / 1024) * Math.sin(4 * phi)
                - 35 * e3 / 3072 * Math.sin(6 * phi));
        double east = 500000 + k0 * n * (aa + (1 - t + c) * Math.pow(aa, 3) / 6
                + (5 - 18 * t + t * t + 72 * c - 58 * ep2) * Math.pow(aa, 5) / 120);
        double north = k0 * (m + n * Math.tan(phi) * (aa * aa / 2
                + (5 - t + 9 * c + 4 * c * c) * Math.pow(aa, 4) / 24
                + (61 - 58 * t + t * t + 600 * c - 330 * ep2) * Math.pow(aa, 6) / 720));
        if (lat < 0) north += 10000000;
        return String.format(Locale.US, "UTM zona %d %s: E %.1f m, N %.1f m",
                zone, lat < 0 ? "Sur" : "Norte", east, north);
    }
}
