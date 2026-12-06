package de.openwebrx.qiwiq;

import org.junit.Test;

import java.net.URISyntaxException;

import static org.junit.Assert.assertEquals;

public class ReceiverAddressTest {
    @Test
    public void addsHttpSchemeToLocalReceiverAddress() throws URISyntaxException {
        assertEquals("http://192.168.1.20:8073", ReceiverAddress.normalize("  192.168.1.20:8073  "));
    }

    @Test
    public void preservesHttpsAndReceiverPath() throws URISyntaxException {
        assertEquals("https://radio.example.org/openwebrx", ReceiverAddress.normalize(
                "https://radio.example.org/openwebrx"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnsupportedScheme() throws URISyntaxException {
        ReceiverAddress.normalize("ftp://radio.example.org");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsEmbeddedCredentials() throws URISyntaxException {
        ReceiverAddress.normalize("https://user:password@radio.example.org");
    }
}
