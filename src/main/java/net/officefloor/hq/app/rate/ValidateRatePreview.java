package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestParam;

/** Check the grade and candidate percent of a rate preview, as the rate form would. */
public class ValidateRatePreview {

    private static final Pattern PCT = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");

    public void validate(@RequestParam(value = "grade", required = false) String grade,
            @RequestParam(value = "pct", required = false) String pct, Out<RatePreviewInput> input)
            throws InvalidRateException {
        String g = grade == null ? "" : grade.trim();
        if (!net.officefloor.hq.app.sheet.Sheet.isGradeCode(g)) {
            throw new InvalidRateException(RateRules.UNKNOWN_GRADE);
        }
        String p = pct == null ? "" : pct.trim();
        if (!PCT.matcher(p).matches()) {
            throw new InvalidRateException("The rate must be a percent of 0.00 or more, with up to two decimals.");
        }
        input.set(new RatePreviewInput(g, new BigDecimal(p).setScale(2)));
    }
}
