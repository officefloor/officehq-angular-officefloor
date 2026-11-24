package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/** The preview date of the signed-in user's screen, sent with each request in the {@value #HEADER}
 *  header (yyyy-MM-dd). While set, what the screen is shown is worked out as if the sheet's today were
 *  that date, over the sheet's current records; changes still use the sheet's real today. */
public final class PreviewDate {

    public static final String HEADER = "X-Preview-Date";

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private PreviewDate() {
    }

    /** The header's text, trimmed; '' when not sent. */
    public static String text(HttpServletRequest http) {
        String value = http == null ? null : http.getHeader(HEADER);
        return value == null ? "" : value.trim();
    }

    /** The preview date, or null when none is set or it is not a real date. */
    public static LocalDate of(HttpServletRequest http) {
        String text = text(http);
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** As {@link #of}, refusing a preview date that is sent but not a real date. */
    public static LocalDate required(HttpServletRequest http) throws InvalidTodayException {
        LocalDate date = of(http);
        if (date == null && !text(http).isEmpty()) {
            throw new InvalidTodayException("The preview date must be a real date (yyyy-mm-dd).");
        }
        return date;
    }
}
