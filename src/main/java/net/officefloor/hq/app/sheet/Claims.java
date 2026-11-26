package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Checks a claim's fields; a refusal throws and nothing is written. */
final class Claims {
    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,12}(\\.\\d{1,2})?");

    private Claims() {
    }

    /** The amount: a number with up to two decimals; a negative one is a correction. */
    static BigDecimal amount(ClaimRequest request) throws InvalidSheetException {
        String text = request == null || request.amount() == null ? "" : request.amount().trim();
        if (text.isEmpty()) {
            throw new InvalidSheetException("An amount is required.");
        }
        if (!AMOUNT.matcher(text).matches()) {
            throw new InvalidSheetException("The amount must be a number with at most two decimals.");
        }
        return new BigDecimal(text).setScale(2);
    }

    /** The date, or the sheet's today when blank. */
    static LocalDate date(ClaimRequest request, LocalDate today) throws InvalidSheetException {
        String text = request == null || request.date() == null ? "" : request.date().trim();
        if (text.isEmpty()) {
            return today;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The date must be a date (yyyy-mm-dd).");
        }
    }

    static String note(ClaimRequest request) throws InvalidSheetException {
        String note = request == null || request.note() == null ? "" : request.note().strip();
        if (note.length() > 2000) {
            throw new InvalidSheetException("A note must be at most 2000 characters.");
        }
        return note;
    }

    /**
     * The number of the claim a correction corrects: required for a negative amount, and it must be a
     * SETTLED claim of the same person on the sheet; refused for any other amount. Null for a claim that is
     * not a correction.
     */
    static Long corrects(ClaimRequest request, BigDecimal amount, String sheetId, long personId, SheetStore store)
            throws InvalidSheetException {
        String text = request == null || request.corrects() == null ? "" : request.corrects().trim();
        if (amount.signum() >= 0) {
            if (!text.isEmpty()) {
                throw new InvalidSheetException("Only a correction (a negative amount) names a claim it corrects.");
            }
            return null;
        }
        if (text.isEmpty()) {
            throw new InvalidSheetException("A correction must name, by number, the settled claim it corrects.");
        }
        long number;
        try {
            number = Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("The claim corrected must be given by its number.");
        }
        if (!store.isSettledClaimOf(sheetId, personId, number)) {
            throw new InvalidSheetException("Claim " + number + " is not a settled claim of this person.");
        }
        return number;
    }

    /** An id taken from the path; refused with {@code what} when not a number. */
    static long id(String text, String what) throws InvalidSheetException {
        try {
            return Long.parseLong(text == null ? "" : text.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetException(what);
        }
    }
}
