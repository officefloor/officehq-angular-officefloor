package net.officefloor.hq.app.setting;

import java.util.Locale;
import java.util.Optional;

/** A user's role on a sheet. Any name without one assigned is a clerk. */
public enum Role {
    CLERK, STEWARD, VIEWER, RESTRICTED;

    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Role> parse(String raw) {
        String v = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        for (Role r : values()) {
            if (r.label().equals(v)) return Optional.of(r);
        }
        return Optional.empty();
    }
}
