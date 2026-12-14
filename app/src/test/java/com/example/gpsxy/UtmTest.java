package com.example.gpsxy;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class UtmTest {
    @Test public void convertsBothHemispheresAndSpecialZones() {
        assertEquals("UTM zona 18 Norte: E 583959.4 m, N 4507351.0 m", Utm.format(40.7128, -74.006));
        assertEquals("UTM zona 56 Sur: E 334368.6 m, N 6250948.3 m", Utm.format(-33.8688, 151.2093));
        assertEquals("UTM zona 32 Norte: E 332705.2 m, N 6655205.5 m", Utm.format(60, 6));
        assertEquals("UTM zona 33 Norte: E 615914.5 m, N 8663320.2 m", Utm.format(78, 20));
    }

    @Test public void reportsCoordinatesOutsideUtmCoverage() {
        assertEquals("UTM no disponible en esta ubicación", Utm.format(85, 0));
    }
}
