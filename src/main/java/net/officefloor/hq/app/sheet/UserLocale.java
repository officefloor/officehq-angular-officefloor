package net.officefloor.hq.app.sheet;

import java.util.Set;

/** A user's locale: how the screen shows figures to that user. */
public record UserLocale(String locale) {

    /** The locale every user has until they choose another. */
    public static final String DEFAULT = "en";

    /** The locales a user may choose. */
    public static final Set<String> CHOICES = Set.of("en", "de");
}
