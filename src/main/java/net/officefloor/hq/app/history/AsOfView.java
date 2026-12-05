package net.officefloor.hq.app.history;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * The as-of date the signed-in user's screen is shown at, as the screen sends it in the X-As-Of header: while
 * one is set, the screen reads the sheet as it stood at the end of that date and every change it asks for is
 * refused. It belongs to that screen alone; nothing about it is stored.
 */
public final class AsOfView {
    /** The header the screen sends its as-of date in (yyyy-mm-dd; absent or blank: none). */
    public static final String HEADER = "X-As-Of";

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private AsOfView() {
    }

    /** Whether the request carries an as-of date at all (even one that is not a date). */
    public static boolean isSet(HttpServletRequest request) {
        String raw = request.getHeader(HEADER);
        return raw != null && !raw.trim().isEmpty();
    }

    /** The as-of date the request is made at; null when none (or not a date). */
    public static LocalDate of(HttpServletRequest request) {
        String raw = request.getHeader(HEADER);
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return LocalDate.parse(raw.trim(), ISO);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
