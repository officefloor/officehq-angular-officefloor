package net.officefloor.hq.app.rate;

import java.util.Set;
import java.util.regex.Pattern;

/** A validated rate body: grade, rate in hundredths of a percent, and user. */
public record RateInput(String grade, long bp, String user) {

    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern RATE = Pattern.compile("\\d{1,7}(\\.\\d{1,2})?");

    public static RateInput of(RateRequest request) throws InvalidRateException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String rate = request == null || request.rate() == null ? "" : request.rate().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidRateException("Sign in first.");
        if (!GRADES.contains(grade)) throw new InvalidRateException("Choose a grade: A, B or C.");
        if (rate.isEmpty()) throw new InvalidRateException("Enter a rate.");
        if (!RATE.matcher(rate).matches())
            throw new InvalidRateException("Enter a rate of 0.00 or more, with up to two decimals.");
        String[] parts = rate.split("\\.");
        long bp = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) bp += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        return new RateInput(grade, bp, user);
    }
}
