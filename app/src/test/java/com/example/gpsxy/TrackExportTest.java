package com.example.gpsxy;

import org.junit.Test;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertEquals;

public class TrackExportTest {
    private TrackStore.Point point(double lat, double lon, int color, boolean split) {
        TrackStore.Point point = new TrackStore.Point();
        point.lat = lat;
        point.lon = lon;
        point.time = 1700000000000L;
        point.color = color;
        point.breakBefore = split;
        return point;
    }

    private Document document(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }

    @Test public void gpxPreservesPointsAndPauseBoundaries() throws Exception {
        List<TrackStore.Point> points = Arrays.asList(point(1, 2, 0xff0000ff, true),
                point(3, 4, 0xffff0000, false), point(5, 6, 0xffff0000, true));
        StringWriter out = new StringWriter();
        TrackExport.gpx(out, points);
        Document doc = document(out.toString());
        assertEquals(2, doc.getElementsByTagNameNS("*", "trkseg").getLength());
        assertEquals(3, doc.getElementsByTagNameNS("*", "trkpt").getLength());
        assertEquals("2023-11-14T22:13:20Z", doc.getElementsByTagNameNS("*", "time").item(0).getTextContent());
    }

    @Test public void kmlUsesNewColorOnlyForSubsequentSegments() throws Exception {
        List<TrackStore.Point> points = Arrays.asList(point(1, 2, 0xff0000ff, true),
                point(3, 4, 0xff0000ff, false), point(5, 6, 0xffff0000, false),
                point(7, 8, 0xffff0000, true));
        StringWriter out = new StringWriter();
        TrackExport.kml(out, points);
        Document doc = document(out.toString());
        assertEquals(2, doc.getElementsByTagNameNS("*", "LineString").getLength());
        assertEquals("ffff0000", doc.getElementsByTagNameNS("*", "color").item(0).getTextContent());
        assertEquals("ff0000ff", doc.getElementsByTagNameNS("*", "color").item(1).getTextContent());
        assertEquals(2, doc.getElementsByTagNameNS("*", "Point").getLength());
    }
}
