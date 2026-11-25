package net.officefloor.hq.app.preview;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * A user's preview date: while their screen reads the sheet with one set, every figure is worked out
 * as if the sheet's today were that date, over the sheet's current records. It applies to reads
 * (GET) only and only for the request in hand — every change goes by the sheet's real today.
 */
public final class PreviewDate {

    private static final ThreadLocal<LocalDate> CURRENT = new ThreadLocal<>();

    private PreviewDate() {
    }

    /** The preview date standing in for the sheet's today in this read; null for none. */
    public static LocalDate get() {
        return CURRENT.get();
    }

    /** The sheet's today as this request sees it: the preview date while one is set, else {@code today}
     *  (null stays null: a sheet never loaded has no today, previewed or not). */
    public static LocalDate or(LocalDate today) {
        LocalDate p = CURRENT.get();
        return p != null && today != null ? p : today;
    }

    static void set(LocalDate date) {
        if (date == null) CURRENT.remove();
        else CURRENT.set(date);
    }

    /** The preview date a screen asked for (yyyy-mm-dd); null when none (or not a date). */
    static LocalDate param(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
