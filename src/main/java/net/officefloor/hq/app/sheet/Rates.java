package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.regex.Pattern;

/** Checks a rate's fields and works out what is due at a rate. */
final class Rates {
    private static final Pattern RATE = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");
    private static final BigDecimal HUNDRED = new BigDecimal(100);

    private Rates() {
    }

    static String grade(RateRequest request) throws InvalidSheetException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!People.isGrade(grade)) {
            throw new InvalidSheetException("The grade must be A, B or C.");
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

    /** {@code amount} times the grade's rate, divided by 100, rounded half up to two decimals; null when the grade has no rate. */
    static String due(BigDecimal amount, String grade, Map<String, BigDecimal> rates) {
        BigDecimal rate = rates.get(grade);
        if (rate == null) {
            return null;
        }
        return amount.multiply(rate).divide(HUNDRED).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
