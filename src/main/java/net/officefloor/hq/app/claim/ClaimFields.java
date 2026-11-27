package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.InvalidSheetException;

/** Checks a claim's fields; a refused field writes nothing. */
public final class ClaimFields {
    private ClaimFields() {
    }

    /** The amount: required, a number 0.00 or more with at most two decimals. */
    public static BigDecimal amount(ClaimRequest request) throws InvalidSheetException {
        String raw = request == null || request.amount() == null ? "" : request.amount().trim();
        if (raw.isEmpty()) throw new InvalidSheetException("Enter an amount.");
        if (!raw.matches("\\d{1,12}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter an amount of 0.00 or more, with at most two decimals.");
        return new BigDecimal(raw).setScale(2);
    }

    /** The date: yyyy-mm-dd, or the sheet's today when left blank. */
    public static LocalDate date(ClaimRequest request, LocalDate today) throws InvalidSheetException {
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        if (raw.isEmpty()) return today;
        if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter the date as yyyy-mm-dd.");
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real date.");
        }
    }

    /** The note: may be empty. */
    public static String note(ClaimRequest request) throws InvalidSheetException {
        String note = request == null || request.note() == null ? "" : request.note().trim();
        if (note.length() > 1000) throw new InvalidSheetException("The note is too long.");
        return note;
    }
}
