package net.officefloor.hq.app.history;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * The preview date the signed-in user's screen is shown at, as the screen sends it in the X-Preview header with
 * every read: while one is set, the sheet's current records are read as if the sheet's today were that date (the
 * grade, terms, flags, settings and plan dates in force on it). It only ever applies to a read (see PreviewScope):
 * every change still uses the sheet's real today. It belongs to that screen alone; nothing about it is stored.
 */
public final class PreviewView {
    /** The header the screen sends its preview date in (yyyy-mm-dd; absent or blank: none). */
    public static final String HEADER = "X-Preview";

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private static final ThreadLocal<LocalDate> CURRENT = new ThreadLocal<>();

    private PreviewView() {
    }

    /** The preview date the read being answered is made at; null when none. */
    public static LocalDate current() {
        return CURRENT.get();
    }

    /** The preview date of the read being answered, else the sheet's today given. */
    public static LocalDate orToday(LocalDate today) {
        LocalDate preview = CURRENT.get();
        return preview != null ? preview : today;
    }

    /** The preview date in a header value; null when none (or not a date). */
    static LocalDate parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return LocalDate.parse(raw.trim(), ISO);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static void set(LocalDate date) {
        if (date == null) CURRENT.remove();
        else CURRENT.set(date);
    }
}
