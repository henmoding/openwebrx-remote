package de.openwebrx.qiwiq;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertArrayEquals;

public class CountryBoundsTest {
    @Test
    public void parsesNominatimBoundsInSouthNorthWestEastOrder() throws IOException {
        assertArrayEquals(
                new double[]{47.2701114, 55.0991610, 5.8663153, 15.0419309},
                CountryBounds.parse(
                        new String[]{"47.2701114", "55.0991610", "5.8663153", "15.0419309"}),
                0);
    }

    @Test(expected = IOException.class)
    public void rejectsInvalidCountryBounds() throws IOException {
        CountryBounds.parse(new String[]{"95", "105", "5", "15"});
    }
}
