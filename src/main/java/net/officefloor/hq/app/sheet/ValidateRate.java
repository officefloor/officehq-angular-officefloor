package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a rate: the grade is A, B or C and the rate a percent from 0 to 100 with at most two decimals. */
public class ValidateRate {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@RequestBody RateRequest request, Out<ValidRate> rate) throws InvalidRateException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String text = request == null || request.rate() == null ? "" : request.rate().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidRateException("Choose a grade of A, B or C");
        }
        if (text.isEmpty()) {
            throw new InvalidRateException("Enter a rate");
        }
        if (!text.matches("\\d+(\\.\\d{1,2})?")) {
            throw new InvalidRateException("A rate must be a percent from 0.00 to 100.00 with at most two decimals");
        }
        BigDecimal value = new BigDecimal(text).setScale(2);
        if (value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidRateException("A rate must be a percent from 0.00 to 100.00 with at most two decimals");
        }
        rate.set(new ValidRate(grade, value));
    }
}
