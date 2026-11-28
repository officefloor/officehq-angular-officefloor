package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetException;

/** The rate form's rules: a grade, a percent and optional from/to dates, checked and parsed. */
public final class RateFields {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    /** A checked rate: from and to are null when not given. */
    public record Parsed(String grade, BigDecimal pct, LocalDate from, LocalDate to) {
    }

    private RateFields() {
    }

    public static Parsed parse(String rawGrade, String rawPct, String rawFromIn, String rawToIn) throws InvalidSheetException {
        String grade = rawGrade == null ? "" : rawGrade.trim();
        if (!GRADES.contains(grade)) throw new InvalidSheetException("Choose a grade: A, B or C.");
        String raw = rawPct == null ? "" : rawPct.trim();
        if (!raw.matches("\\d{1,3}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter a rate from 0.00 to 100.00, with at most two decimals.");
        BigDecimal pct = new BigDecimal(raw).setScale(2);
        if (pct.compareTo(BigDecimal.valueOf(100)) > 0)
            throw new InvalidSheetException("Enter a rate from 0.00 to 100.00, with at most two decimals.");
        String rawFrom = rawFromIn == null ? "" : rawFromIn.trim();
        LocalDate from = null;
        if (!rawFrom.isEmpty()) {
            try {
                from = LocalDate.parse(rawFrom);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("Enter the from-date as yyyy-mm-dd, or leave it blank.");
            }
        }
        String rawTo = rawToIn == null ? "" : rawToIn.trim();
        LocalDate to = null;
        if (!rawTo.isEmpty()) {
            try {
                to = LocalDate.parse(rawTo);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("Enter the to-date as yyyy-mm-dd, or leave it blank.");
            }
            if (from != null && to.isBefore(from))
                throw new InvalidSheetException("The to-date cannot be before the from-date.");
        }
        return new Parsed(grade, pct, from, to);
    }
}
