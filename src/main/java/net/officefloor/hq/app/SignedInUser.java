package net.officefloor.hq.app;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * The signed-in user's name as the front end sends it on every request: the {@value #HEADER} header,
 * URI-encoded so any name survives the trip.
 */
public final class SignedInUser {
    public static final String HEADER = "X-User";

    private SignedInUser() {
    }

    /** The decoded name from the header; "unknown" when it is missing or blank. */
    public static String name(String header) {
        if (header == null) {
            return "unknown";
        }
        String name;
        try {
            name = URLDecoder.decode(header.replace("+", "%2B"), StandardCharsets.UTF_8).trim();
        } catch (IllegalArgumentException e) {
            name = header.trim();
        }
        return name.isEmpty() ? "unknown" : name;
    }
}
