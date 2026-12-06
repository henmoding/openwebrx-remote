package de.openwebrx.qiwiq;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

final class ReceiverAddress {
    private ReceiverAddress() {
    }

    static String normalize(String value) throws URISyntaxException {
        String address = value == null ? "" : value.trim();
        if (address.isEmpty()) {
            throw new IllegalArgumentException("Enter a receiver address.");
        }

        int schemeSeparator = address.indexOf("://");
        if (schemeSeparator > 0
                && !address.substring(0, schemeSeparator).matches("(?i)https?")) {
            throw new IllegalArgumentException("Use an http or https receiver address.");
        }
        if (!address.matches("(?i)^https?://.*")) {
            address = "http://" + address;
        }

        URI uri = new URI(address);
        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.toLowerCase(Locale.ROOT).equals("http")
                && !scheme.toLowerCase(Locale.ROOT).equals("https"))) {
            throw new IllegalArgumentException("Use an http or https receiver address.");
        }
        if (uri.getHost() == null || uri.getHost().isEmpty() || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("Enter a valid receiver address without embedded credentials.");
        }

        return uri.toASCIIString();
    }
}
