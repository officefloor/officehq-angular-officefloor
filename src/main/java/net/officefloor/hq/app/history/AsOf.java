package net.officefloor.hq.app.history;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.function.Function;
import java.util.function.Supplier;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A signed-in user's as-of view: every read carries the as-of date (the {@code asof} request
 * parameter) while it is set, and is answered from the sheet as it stood at the end of that date
 * ({@link ChangeHistory#asOf}); every change carrying it is refused ({@link AsOfFilter}).
 */
public final class AsOf {
    /** The request parameter carrying the as-of date (yyyy-mm-dd). */
    public static final String PARAM = "asof";
    /** Why a change is refused while the as-of date is set. */
    public static final String REFUSED = "Clear the as-of date to make changes.";

    private AsOf() {
    }

    /** The as-of date given; null when blank (the live sheet). */
    public static LocalDate parse(String asof) throws InvalidSheetException {
        String text = asof == null ? "" : asof.trim();
        if (text.isEmpty()) return null;
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the as-of date as yyyy-mm-dd.");
        }
    }

    /** Read the live sheet ({@code live}) or, with an as-of date, the sheet as it stood then. */
    public static <T> T read(ChangeHistory history, String sheetId, String asof, Supplier<T> live,
            Function<JdbcTemplate, T> reads) throws InvalidSheetException {
        LocalDate date = parse(asof);
        return date == null ? live.get() : history.asOf(sheetId, date, reads);
    }
}
