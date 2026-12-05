package net.officefloor.hq.app.locale;

import java.util.List;

/** A user's locale. */
public record UserLocale(String user, String locale) {
    /** The locale of a user who never chose one. */
    public static final String DEFAULT = "en";
    /** The locales a user may choose. */
    public static final List<String> CHOICES = List.of("en", "de");
}
