package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateRatePreview {
    private static final Pattern PERCENT = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");
    private static final BigDecimal MAX = new BigDecimal("99999.99");

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId,
            net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody RatePreviewRequest request, Out<ValidRatePreview> body)
            throws InvalidRateException {
        String g = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grades.isGrade(sheetId, g)) {
            throw new InvalidRateException("The grade must be one of the sheet's grades.");
        }
        String rate = request.rate() == null ? "" : request.rate().trim();
        if (rate.isEmpty()) {
            throw new InvalidRateException("A preview needs a candidate percent.");
        }
        if (!PERCENT.matcher(rate).matches() || new BigDecimal(rate).compareTo(MAX) > 0) {
            throw new InvalidRateException("The rate must be a percent from 0.00 to 99999.99 with up to two decimals.");
        }
        body.set(new ValidRatePreview(g, new BigDecimal(rate).setScale(2)));
    }
}
