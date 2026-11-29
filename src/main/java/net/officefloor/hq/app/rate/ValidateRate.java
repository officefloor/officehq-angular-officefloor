package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a set of a rate before anything is written: a signed-in user, a loaded sheet, a grade of
 * A, B or C and a percent of 0.00 or more with at most two decimals. Publishes the checked rate.
 */
public class ValidateRate {

    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern PCT = Pattern.compile("\\d{1,7}(\\.\\d{1,2})?");

    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("grade") String grade,
            @RequestBody RateRequest request, RateRepository repository, Out<ValidRate> rate)
            throws InvalidRateException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String g = grade == null ? "" : grade.trim();
        String pct = request == null || request.pct() == null ? "" : request.pct().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidRateException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidRateException("Load the sheet first.");
        }
        if (!GRADES.contains(g)) {
            throw new InvalidRateException("Choose a grade of A, B or C.");
        }
        if (pct.isEmpty()) {
            throw new InvalidRateException("Enter a rate.");
        }
        if (!PCT.matcher(pct).matches()) {
            throw new InvalidRateException("Enter a rate of 0.00 or more, with at most two decimals.");
        }
        rate.set(new ValidRate(by, id, g, new BigDecimal(pct).setScale(2, RoundingMode.UNNECESSARY)));
    }
}
