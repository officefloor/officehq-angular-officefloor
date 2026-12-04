package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;

/** The rate form's rules, shared by the form and the rate import. */
public final class RateRules {
    private RateRules() {
    }

    /** The form of a grade code (whether the sheet has it is checked where the sheet is known). */
    private static final java.util.regex.Pattern GRADE = java.util.regex.Pattern.compile("[A-Z]{1,3}");
    private static final Pattern RATE = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");
    private static final BigDecimal MAX = new BigDecimal("99999.99");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    /** The rate form's rules: the checked fields, or refused with the form's message. */
    public static RateFields check(RateRequest request) throws InvalidSheetRequestException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim().toUpperCase();
        if (!GRADE.matcher(grade).matches()) {
            throw new InvalidSheetRequestException("Choose one of the sheet's grades.");
        }
        String rate = request.rate() == null ? "" : request.rate().trim();
        if (rate.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a rate.");
        }
        if (!RATE.matcher(rate).matches() || new BigDecimal(rate).compareTo(MAX) > 0) {
            throw new InvalidSheetRequestException("Enter a rate from 0.00 to 99999.99 with up to two decimals.");
        }
        String rawFrom = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!rawFrom.isEmpty()) {
            try {
                from = LocalDate.parse(rawFrom, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a from-date as yyyy-mm-dd.");
            }
        }
        String rawTo = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!rawTo.isEmpty()) {
            try {
                to = LocalDate.parse(rawTo, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a to-date as yyyy-mm-dd.");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidSheetRequestException("The to-date cannot be before the from-date.");
            }
        }
        return new RateFields(grade, new BigDecimal(rate).setScale(2), from, to);
    }

    /** The RATE_SET audit record of a rate set on a sheet by a user. */
    public static String audited(String sheet, String by, Rate saved) {
        return "RATE_SET sheet=" + sheet + " by=" + by + " grade=" + saved.grade()
                + " rate=" + saved.rate() + (saved.from() == null ? "" : " from=" + saved.from())
                + (saved.to() == null ? "" : " to=" + saved.to());
    }
}
