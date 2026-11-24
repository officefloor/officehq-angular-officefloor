package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.regex.Pattern;

/** A validated rate body: grade, rate in hundredths of a percent, from-date (null: from the
 *  beginning of time) and user. */
public record RateInput(String grade, long bp, LocalDate from, LocalDate to, String user) {

    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern RATE = Pattern.compile("\\d{1,7}(\\.\\d{1,2})?");

    public static RateInput of(RateRequest request) throws InvalidRateException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String rate = request == null || request.rate() == null ? "" : request.rate().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        String toText = request == null || request.to() == null ? "" : request.to().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidRateException("Sign in first.");
        if (!GRADES.contains(grade)) throw new InvalidRateException("Choose a grade: A, B or C.");
        if (rate.isEmpty()) throw new InvalidRateException("Enter a rate.");
        if (!RATE.matcher(rate).matches())
            throw new InvalidRateException("Enter a rate of 0.00 or more, with up to two decimals.");
        String[] parts = rate.split("\\.");
        long bp = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) bp += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        LocalDate from = null;
        if (!fromText.isEmpty()) {
            try {
                from = LocalDate.parse(fromText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a from-date as yyyy-mm-dd.");
            }
        }
        LocalDate to = null;
        if (!toText.isEmpty()) {
            try {
                to = LocalDate.parse(toText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a to-date as yyyy-mm-dd.");
            }
        }
        if (from != null && to != null && to.isBefore(from))
            throw new InvalidRateException("The to-date cannot be before the from-date.");
        return new RateInput(grade, bp, from, to, user);
    }
}
