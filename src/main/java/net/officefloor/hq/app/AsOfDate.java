package net.officefloor.hq.app;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * The as-of date a screen reads the sheet at: the sheet as it stood at the end of the last day on or
 * before it (every change made while the sheet's today was on or before it), that date standing in for
 * the sheet's today. Blank or malformed is none: the sheet as it is now.
 */
public final class AsOfDate {
    private AsOfDate() {
    }

    /** The as-of date of a request parameter; null for none. */
    public static LocalDate parse(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
