package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.regex.Pattern;

/** The rate form's rules, shared by setting one rate and importing many. */
final class RateRules {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern PCT = Pattern.compile("\\d{1,7}(\\.\\d{1,2})?");

    private RateRules() {
    }

    /** Checks a grade and rate with the rate form's rules, giving the rate as read; throws when it is refused. */
    public static ValidRate check(String grade, RateRequest request) throws InvalidRateException {
        String g = grade == null ? "" : grade.trim();
        String pct = request == null || request.pct() == null ? "" : request.pct().trim();
        if (!GRADES.contains(g)) {
            throw new InvalidRateException("The grade must be A, B or C.");
        }
        if (!PCT.matcher(pct).matches()) {
            throw new InvalidRateException(
                    "The rate must be a percent of 0.00 or more, with up to two decimals.");
        }
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty()) {
            try {
                if (!fromText.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", fromText, 0);
                from = LocalDate.parse(fromText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a date (yyyy-mm-dd), or blank.");
            }
        }
        String toText = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!toText.isEmpty()) {
            try {
                if (!toText.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", toText, 0);
                to = LocalDate.parse(toText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The to-date must be a date (yyyy-mm-dd), or blank.");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidRateException("The to-date must not be before the from-date.");
            }
        }
        String[] parts = pct.split("\\.");
        String frac = parts.length > 1 ? (parts[1] + "00").substring(0, 2) : "00";
        return new ValidRate(g, Long.parseLong(parts[0]) * 100 + Long.parseLong(frac), from, to);
    }
}
