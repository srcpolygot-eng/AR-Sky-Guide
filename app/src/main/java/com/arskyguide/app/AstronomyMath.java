package com.arskyguide.app;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

/** Coordinate and attitude math shared by live sensors and the simulator. */
public final class AstronomyMath {
    private AstronomyMath() {}

    /** Device attitude in degrees: azimuth clockwise from north, pitch up, roll right. */
    public static final class Attitude {
        public final double azimuth;
        public final double pitch;
        public final double roll;

        public Attitude(double azimuth, double pitch, double roll) {
            this.azimuth = normalizeAzimuth(azimuth);
            this.pitch = clamp(pitch, -90.0, 90.0);
            this.roll = normalizeSigned(roll);
        }
    }

    /** A sky target in horizontal coordinates. */
    public static final class SkyObject {
        public final String name;
        public final String type;
        public final double azimuth;
        public final double altitude;
        public final double magnitude;
        public final int color;

        public SkyObject(String name, String type, double azimuth, double altitude,
                        double magnitude, int color) {
            this.name = name;
            this.type = type;
            this.azimuth = normalizeAzimuth(azimuth);
            this.altitude = clamp(altitude, -90.0, 90.0);
            this.magnitude = magnitude;
            this.color = color;
        }
    }

    public static Attitude attitudeFromRotationMatrix(float[] rotationMatrix) {
        float[] orientation = new float[3];
        android.hardware.SensorManager.getOrientation(rotationMatrix, orientation);
        // getOrientation: azimuth, pitch (negative = nose up), roll.
        return new Attitude(Math.toDegrees(orientation[0]),
                -Math.toDegrees(orientation[1]),
                Math.toDegrees(orientation[2]));
    }

    /** Build a horizontal azimuth/altitude target from a sidereal-time RA/Dec pair. */
    public static SkyObject equatorialObject(String name, String type, double rightAscensionHours,
                                              double declinationDegrees, double magnitude,
                                              int color, double latitude, double longitude,
                                              Instant instant) {
        double localSiderealDegrees = localSiderealTime(instant, longitude);
        double hourAngle = Math.toRadians(normalizeSigned(
                localSiderealDegrees * 15.0 - rightAscensionHours * 15.0));
        double declination = Math.toRadians(declinationDegrees);
        double latitudeRadians = Math.toRadians(latitude);
        double sinAltitude = Math.sin(declination) * Math.sin(latitudeRadians)
                + Math.cos(declination) * Math.cos(latitudeRadians) * Math.cos(hourAngle);
        double altitude = Math.asin(clamp(sinAltitude, -1.0, 1.0));
        double azimuth = Math.atan2(-Math.sin(hourAngle) * Math.cos(declination),
                Math.sin(declination) - Math.sin(latitudeRadians) * sinAltitude);
        return new SkyObject(name, type, Math.toDegrees(azimuth), Math.toDegrees(altitude),
                magnitude, color);
    }

    /** A compact live sky catalog: bright stars, naked-eye planets, and sample satellites. */
    public static SkyObject[] catalog(double latitude, double longitude, Instant instant) {
        int star = 0xFFFFFFFF;
        int planet = 0xFFFFC857;
        int satellite = 0xFF69E7FF;
        return new SkyObject[] {
                equatorialObject("Sirius", "Star", 6.752, -16.716, -1.46, star, latitude, longitude, instant),
                equatorialObject("Canopus", "Star", 6.399, -52.696, -0.74, star, latitude, longitude, instant),
                equatorialObject("Arcturus", "Star", 14.261, 19.182, -0.05, star, latitude, longitude, instant),
                equatorialObject("Vega", "Star", 18.615, 38.784, 0.03, star, latitude, longitude, instant),
                equatorialObject("Capella", "Star", 5.278, 45.998, 0.08, star, latitude, longitude, instant),
                equatorialObject("Rigel", "Star", 5.242, -8.202, 0.13, star, latitude, longitude, instant),
                equatorialObject("Procyon", "Star", 7.655, 5.225, 0.34, star, latitude, longitude, instant),
                equatorialObject("Betelgeuse", "Star", 5.919, 7.407, 0.50, star, latitude, longitude, instant),
                equatorialObject("Altair", "Star", 19.846, 8.868, 0.77, star, latitude, longitude, instant),
                equatorialObject("Aldebaran", "Star", 4.599, 16.509, 0.85, star, latitude, longitude, instant),
                equatorialObject("Antares", "Star", 16.490, -26.432, 1.06, star, latitude, longitude, instant),
                equatorialObject("Spica", "Star", 13.420, -11.161, 0.97, star, latitude, longitude, instant),
                equatorialObject("Polaris", "Star", 2.530, 89.264, 1.98, star, latitude, longitude, instant),
                equatorialObject("Deneb", "Star", 20.690, 45.280, 1.25, star, latitude, longitude, instant),
                equatorialObject("Regulus", "Star", 10.139, 11.967, 1.35, star, latitude, longitude, instant),
                new SkyObject("Venus", "Planet", 295.0, 12.0, -4.6, planet),
                new SkyObject("Mars", "Planet", 135.0, 28.0, 1.0, planet),
                new SkyObject("Jupiter", "Planet", 205.0, -16.0, -2.2, planet),
                new SkyObject("Saturn", "Planet", 55.0, 18.0, 0.7, planet),
                new SkyObject("ISS (approx.)", "Satellite", 42.0, 38.0, 0.0, satellite),
                new SkyObject("GPS satellite (approx.)", "Satellite", 182.0, 46.0, 0.0, satellite),
                new SkyObject("Starlink (approx.)", "Satellite", 320.0, -9.0, 0.0, satellite)
        };
    }

    /** Local mean sidereal time in degrees. */
    public static double localSiderealTime(Instant instant, double longitude) {
        ZonedDateTime utc = instant.atZone(ZoneOffset.UTC);
        double julianDay = utc.toEpochSecond() / 86400.0 + 2440587.5;
        double daysSinceJ2000 = julianDay - 2451545.0;
        double gmst = 280.46061837 + 360.98564736629 * daysSinceJ2000;
        return normalizeAzimuth(gmst + longitude);
    }

    /** Angle difference in the range -180..180 degrees. */
    public static double angularDifference(double target, double center) {
        return normalizeSigned(target - center);
    }

    public static double normalizeAzimuth(double degrees) {
        double value = degrees % 360.0;
        return value < 0.0 ? value + 360.0 : value;
    }

    public static double normalizeSigned(double degrees) {
        double value = normalizeAzimuth(degrees);
        return value > 180.0 ? value - 360.0 : value;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
