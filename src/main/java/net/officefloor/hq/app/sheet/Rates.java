package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Checks a rate's fields and works out what is due at a rate. */
final class Rates {
    private static final Pattern RATE = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");
    private static final BigDecimal HUNDRED = new BigDecimal(100);

    private Rates() {
    }

    static String grade(RateRequest request, SheetStore store, String id) throws InvalidSheetException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!People.isGrade(store, id, grade)) {
            throw new InvalidSheetException("The grade must be one of the sheet's grades.");
        }
        return grade;
    }

    /** The rate: a percent of 0.00 or more with at most two decimals. */
    static BigDecimal rate(RateRequest request) throws InvalidSheetException {
        String text = request == null || request.rate() == null ? "" : request.rate().trim();
        if (text.isEmpty()) {
            throw new InvalidSheetException("A rate is required.");
        }
        if (!RATE.matcher(text).matches()) {
            throw new InvalidSheetException("The rate must be a percent of 0.00 or more with at most two decimals.");
        }
        return new BigDecimal(text).setScale(2);
    }

    /** The from-date, or null (from the beginning of time) when blank. */
    static LocalDate from(RateRequest request) throws InvalidSheetException {
        String text = request == null || request.from() == null ? "" : request.from().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The from-date must be a date (yyyy-mm-dd).");
        }
    }

    /** The to-date, or null (no end) when blank; refused when before {@code from}. */
    static LocalDate to(RateRequest request, LocalDate from) throws InvalidSheetException {
        String text = request == null || request.to() == null ? "" : request.to().trim();
        if (text.isEmpty()) {
            return null;
        }
        LocalDate to;
        try {
            to = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The to-date must be a date (yyyy-mm-dd).");
        }
        if (from != null && to.isBefore(from)) {
            throw new InvalidSheetException("The to-date must not be before the from-date.");
        }
        return to;
    }

    /**
     * {@code amount} times the grade's rate in force on {@code date}, divided by 100, rounded to two decimals by
     * {@code mode}; null when no rate of the grade is in force on that date.
     */
    static String due(BigDecimal amount, String grade, LocalDate date, RateTable rates, RoundingMode mode) {
        BigDecimal rate = rates.on(grade, date);
        if (rate == null) {
            return null;
        }
        return amount.multiply(rate).divide(HUNDRED).setScale(2, mode).toPlainString();
    }
}
