package de.openwebrx.qiwiq;

import java.io.IOException;

final class CountryBounds {
    private CountryBounds() {
    }

    static double[] parse(String[] coordinates) throws IOException {
        if (coordinates == null || coordinates.length != 4) {
            throw new IOException("Country bounds are incomplete");
        }

        final double south;
        final double north;
        final double west;
        final double east;
        try {
            south = Double.parseDouble(coordinates[0]);
            north = Double.parseDouble(coordinates[1]);
            west = Double.parseDouble(coordinates[2]);
            east = Double.parseDouble(coordinates[3]);
        } catch (NumberFormatException exception) {
            throw new IOException("Country bounds are invalid", exception);
        }

        if (Double.isNaN(south) || Double.isInfinite(south)
                || Double.isNaN(north) || Double.isInfinite(north)
                || Double.isNaN(west) || Double.isInfinite(west)
                || Double.isNaN(east) || Double.isInfinite(east)
                || south < -90 || north > 90 || south >= north
                || west < -180 || west > 180 || east < -180 || east > 180) {
            throw new IOException("Country bounds are invalid");
        }
        return new double[]{south, north, west, east};
    }
}
